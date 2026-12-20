//! Real Streamable HTTP smoke test for the embedded MCP server.
//!
//! Writes only to a throwaway directory under `/home/user/egui-build`, starts a
//! real axum server bound to `127.0.0.1`, and drives the MCP protocol over
//! localhost with curl. No network access is required.

use std::net::TcpListener;
use std::path::{Path, PathBuf};
use std::process::Command;
use std::time::{SystemTime, UNIX_EPOCH};

use eglc::{Core, Phase, Config};
use egui_log_jni::mcp;

fn tmp_dir() -> PathBuf {
    let ns = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    let dir = PathBuf::from(format!("/home/user/egui-build/jni-054-test-{ns}"));
    std::fs::create_dir_all(&dir).unwrap();
    dir
}

fn build_core(dir: &Path) -> Core {
    Core::open(Config {
        dir: dir.to_path_buf(),
        app_id: "jni-054-test".into(),
        app_version: "0.1.0".into(),
        process_tag: "test".into(),
        queue_capacity: 1024,
        ..Default::default()
    })
    .unwrap()
}

fn seed(core: &Core) {
    core.event("app.start", Phase::Start, "app launched", "{}")
        .unwrap();
    let sess = core.start_session("test");
    core.event("ui.page", Phase::Info, "home page", "{}")
        .unwrap();
    for i in 0..12 {
        core.event(
            "deck.card.push",
            Phase::Info,
            &format!("card pushed #{i}"),
            "{}",
        )
        .unwrap();
    }
    core.event("deck.card.push", Phase::Info, "card pushed", "{}")
        .unwrap();
    // Fail-phase event is recorded at Error level.
    core.event("app.crash", Phase::Fail, "crash event", "{}")
        .unwrap();
    core.diag(
        eglc::Level::Fatal,
        "app.crash",
        "fatal crash",
        "{}",
    )
    .unwrap();
    sess.finish().unwrap();
}

fn extract_json(body: &str) -> serde_json::Value {
    let trimmed = body.trim();
    if trimmed.starts_with('{') {
        return serde_json::from_str(trimmed).expect("plain JSON body");
    }
    // SSE frame: take the last `data:` payload line.
    let mut last: Option<&str> = None;
    for line in trimmed.lines() {
        if let Some(v) = line.strip_prefix("data:") {
            last = Some(v.trim());
        }
    }
    let payload = last.expect("SSE data line");
    serde_json::from_str(payload).expect("SSE JSON payload")
}

/// One POST to `/mcp`. Returns (HTTP status, session id from headers, parsed
/// JSON-RPC message).
fn call(
    port: u16,
    sid: Option<&str>,
    body: &str,
    work_dir: &Path,
) -> (u16, Option<String>, serde_json::Value) {
    let header_path = work_dir.join("headers");
    let body_path = work_dir.join("body");
    let mut cmd = Command::new("/usr/bin/curl");
    cmd.arg("-sS")
        .arg("-X")
        .arg("POST")
        .arg(format!("http://127.0.0.1:{port}/mcp"))
        .arg("-H")
        .arg("Content-Type: application/json")
        .arg("-H")
        .arg("Accept: application/json, text/event-stream")
        .arg("-D")
        .arg(header_path.to_str().unwrap())
        .arg("-o")
        .arg(body_path.to_str().unwrap())
        .arg("-w")
        .arg("%{http_code}")
        .arg("-d")
        .arg(body);
    if let Some(id) = sid {
        cmd.arg("-H")
            .arg(format!("Mcp-Session-Id: {id}"));
    }
    let out = cmd.output().expect("curl runs");
    let status: u16 = String::from_utf8_lossy(&out.stdout)
        .trim()
        .parse()
        .expect("curl status code");

    let headers = std::fs::read_to_string(&header_path).unwrap_or_default();
    let mut session_id: Option<String> = None;
    for line in headers.lines() {
        let lower = line.to_ascii_lowercase();
        if let Some(rest) = lower.strip_prefix("mcp-session-id:") {
            session_id = Some(rest.trim().to_string());
        }
    }

    let body_text = std::fs::read_to_string(&body_path).unwrap_or_default();
    let json = if body_text.trim().is_empty() {
        serde_json::json!({})
    } else {
        extract_json(&body_text)
    };
    (status, session_id, json)
}

fn call_tool(
    port: u16,
    sid: Option<&str>,
    id: u64,
    name: &str,
    args: serde_json::Value,
    work_dir: &Path,
) -> serde_json::Value {
    let body = serde_json::json!({
        "jsonrpc": "2.0",
        "id": id,
        "method": "tools/call",
        "params": { "name": name, "arguments": args },
    })
    .to_string();
    let (status, _, resp) = call(port, sid, &body, work_dir);
    assert_eq!(status, 200, "tool {name} HTTP status {status} body={resp}");
    resp
}

#[test]
fn mcp_http_smoke() {
    let dir = tmp_dir();
    let core = build_core(&dir);
    seed(&core);

    // Occupy one loopback port so the server must fall back to an OS ephemeral
    // port instead of binding the requested one.
    let occupied = TcpListener::bind("127.0.0.1:0").unwrap();
    let occupied_port = occupied.local_addr().unwrap().port();

    let handle = mcp::start(core.clone(), occupied_port).expect("server starts");
    assert_ne!(handle.port(), occupied_port, "fallback picked a different port");
    assert!(handle.port() > 0, "reported port is positive");
    let port = handle.port();

    // 1. initialize (stateless: the server does not emit a session id header)
    let init_body = serde_json::json!({
        "jsonrpc": "2.0",
        "id": 1,
        "method": "initialize",
        "params": {
            "protocolVersion": "2025-11-25",
            "capabilities": {},
            "clientInfo": { "name": "rust-test", "version": "0" },
        },
    })
    .to_string();
    let (status, _, init_resp) = call(port, None, &init_body, &dir);
    assert_eq!(status, 200);
    assert_eq!(
        init_resp["result"]["serverInfo"]["name"].as_str().unwrap(),
        "egui-log-mcp"
    );

    // 2. initialized notification
    let init_notify = serde_json::json!({
        "jsonrpc": "2.0",
        "method": "notifications/initialized",
    })
    .to_string();
    let (status, _, _) = call(port, None, &init_notify, &dir);
    assert!(status == 200 || status == 202, "notification accepted");

    // 3. tools/list — five tools, schemas carry arguments
    let list_body = serde_json::json!({
        "jsonrpc": "2.0",
        "id": 2,
        "method": "tools/list",
    })
    .to_string();
    let (_, _, list) = call(port, None, &list_body, &dir);
    let tools: Vec<&str> = list["result"]["tools"]
        .as_array()
        .unwrap()
        .iter()
        .map(|t| t["name"].as_str().unwrap())
        .collect();
    for name in ["triage", "query_logs", "sessions", "stats", "share_logs"] {
        assert!(tools.contains(&name), "tool {name} listed: {tools:?}");
    }

    // 4. triage — fatal/error counted, session with errors reported
    let resp = call_tool(port, None, 3, "triage", serde_json::json!({"limit": 50}), &dir);
    let triage: serde_json::Value =
        serde_json::from_str(resp["result"]["content"][0]["text"].as_str().unwrap()).unwrap();
    assert!(triage["fatal"].as_u64().unwrap() >= 1);
    assert!(triage["error"].as_u64().unwrap() >= 1);
    assert!(
        !triage["sessions_with_errors"]
            .as_array()
            .unwrap()
            .is_empty()
    );
    assert!(triage["verdict"].as_str().unwrap().contains("fatal"));

    // 5. query_logs — diag stream, fatal level, action prefix filter
    let resp = call_tool(
        port,
        None,
        4,
        "query_logs",
        serde_json::json!({"kind": "diag", "min_level": "fatal", "action_prefix": "app"}),
        &dir,
    );
    let page: serde_json::Value =
        serde_json::from_str(resp["result"]["content"][0]["text"].as_str().unwrap()).unwrap();
    let items = page["items"].as_array().unwrap();
    assert!(!items.is_empty(), "fatal diag returned");
    for r in items {
        assert_eq!(r["level"].as_str().unwrap(), "fatal");
    }

    // 6. sessions — test session aggregated with label and counts
    let resp = call_tool(port, None, 5, "sessions", serde_json::json!({}), &dir);
    let sess: serde_json::Value =
        serde_json::from_str(resp["result"]["content"][0]["text"].as_str().unwrap()).unwrap();
    let arr = sess["sessions"].as_array().unwrap();
    let test_sess = arr
        .iter()
        .find(|s| s["label"].as_str().unwrap() == "test")
        .expect("test session aggregated");
    assert!(test_sess["records"].as_u64().unwrap() >= 3);
    assert!(test_sess["fatal"].as_u64().unwrap() >= 1);

    // 7. stats — counts match Core::stats, health fields present
    let resp = call_tool(port, None, 6, "stats", serde_json::json!({}), &dir);
    let stats: serde_json::Value =
        serde_json::from_str(resp["result"]["content"][0]["text"].as_str().unwrap()).unwrap();
    let core_stats = core.stats().unwrap();
    assert_eq!(stats["records"].as_u64().unwrap(), core_stats.records);
    assert!(stats.get("queued").is_some());
    assert!(stats.get("failed_writes").is_some());
    assert_eq!(stats["tz_offset_min"].as_i64().unwrap(), 480);

    // 8. share_logs — default export contains app.start / ui.page, canonical name
    let resp = call_tool(port, None, 7, "share_logs", serde_json::json!({}), &dir);
    let share: serde_json::Value =
        serde_json::from_str(resp["result"]["content"][0]["text"].as_str().unwrap()).unwrap();
    let jsonl = share["jsonl"].as_str().unwrap();
    assert!(jsonl.contains("app.start"));
    assert!(jsonl.contains("ui.page"));
    let name = share["suggested_filename"].as_str().unwrap();
    assert!(name.starts_with("EGUI-"));
    assert!(name.ends_with(".jsonl"));

    // 9. share_logs — small byte cap (minimum 4096) triggers whole-line truncation
    let resp = call_tool(
        port,
        None,
        8,
        "share_logs",
        serde_json::json!({"max_bytes": 4096}),
        &dir,
    );
    let share2: serde_json::Value =
        serde_json::from_str(resp["result"]["content"][0]["text"].as_str().unwrap()).unwrap();
    assert!(share2["truncated"].as_bool().unwrap());
    assert!(share2["records"].as_u64().unwrap() < 19);

    // 10. invalid kind -> JSON-RPC -32602 invalid_params
    let resp = call_tool(
        port,
        None,
        9,
        "query_logs",
        serde_json::json!({"kind": "bogus"}),
        &dir,
    );
    assert_eq!(resp["error"]["code"].as_i64().unwrap(), -32602);

    // 11. invalid order -> JSON-RPC -32602 invalid_params
    let resp = call_tool(
        port,
        None,
        10,
        "query_logs",
        serde_json::json!({"order": "around"}),
        &dir,
    );
    assert_eq!(resp["error"]["code"].as_i64().unwrap(), -32602);

    // 12. stop: graceful shutdown releases the port for rebind
    handle.stop();
    drop(occupied);
    let rebound = TcpListener::bind(("127.0.0.1", port));
    assert!(rebound.is_ok(), "MCP port released after stop");

    let _ = std::fs::remove_dir_all(&dir);
}
