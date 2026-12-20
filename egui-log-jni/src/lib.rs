//! JNI bridge for `com.elegantgeek.egui.app.log.EgLogNative`.
//!
//! Every exported symbol is wrapped in `catch_unwind`: a panic on the Rust
//! side must never cross the FFI boundary into the JVM. Failures return
//! `false` / an error JSON string instead of throwing a Java exception.

pub mod mcp;

use std::path::PathBuf;
use std::sync::Mutex;

use eglc::{Config, Core, Kind, Level, Order, Phase, Query};
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jstring};
use jni::JNIEnv;

// ---------------------------------------------------------------------------
// Payload limits (EGLC frames are bounded; keep callers inside the envelope).
// ---------------------------------------------------------------------------

const LIMIT_ACTION: usize = 128;
const LIMIT_MESSAGE: usize = 60_000;
const LIMIT_FIELDS: usize = 100_000;
const LIMIT_QUERY_MAX: usize = 500;

static CORE: Mutex<Option<Core>> = Mutex::new(None);
static HOST_NAME: Mutex<String> = Mutex::new(String::new());
static MCP_STATE: Mutex<Option<mcp::McpHandle>> = Mutex::new(None);

fn mcp_state_guard() -> std::sync::MutexGuard<'static, Option<mcp::McpHandle>> {
    MCP_STATE.lock().unwrap_or_else(|e| e.into_inner())
}

fn core_guard() -> std::sync::MutexGuard<'static, Option<Core>> {
    CORE.lock().unwrap_or_else(|e| e.into_inner())
}

fn host_name() -> String {
    HOST_NAME
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .clone()
}

fn set_host_name(name: &str) {
    *HOST_NAME.lock().unwrap_or_else(|e| e.into_inner()) = name.to_string();
}

// ---------------------------------------------------------------------------
// Pure helpers (unit-tested below)
// ---------------------------------------------------------------------------

/// Truncate by byte count, cutting at a UTF-8 char boundary.
fn truncate_utf8(s: &str, max_bytes: usize) -> String {
    if s.len() <= max_bytes {
        return s.to_string();
    }
    let mut end = max_bytes;
    while end > 0 && !s.is_char_boundary(end) {
        end -= 1;
    }
    s[..end].to_string()
}

/// Normalize the caller-supplied fields JSON object. Empty/non-object input is
/// replaced by `"{}"`; otherwise the (already object-shaped) text is truncated.
fn normalize_fields(raw: &str, max_bytes: usize) -> String {
    let t = raw.trim();
    if t.is_empty() {
        return "{}".to_string();
    }
    if !t.starts_with('{') {
        return "{}".to_string();
    }
    truncate_utf8(t, max_bytes)
}

fn clamp_limit(v: jint) -> usize {
    v.clamp(1, LIMIT_QUERY_MAX as i32) as usize
}

fn escape_json_into(out: &mut String, s: &str) {
    for c in s.chars() {
        match c {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c if (c as u32) < 0x20 => out.push_str(&format!("\\u{:04x}", c as u32)),
            c => out.push(c),
        }
    }
}

fn json_string(s: &str) -> String {
    let mut o = String::with_capacity(s.len() + 2);
    o.push('"');
    escape_json_into(&mut o, s);
    o.push('"');
    o
}

fn query_error_json(err: &str) -> String {
    format!(
        "{{\"items\":[],\"has_more\":false,\"next_cursor\":null,\"count\":0,\"error\":{}}}",
        json_string(err)
    )
}

fn not_init_query() -> String {
    query_error_json("not_initialized")
}

fn parse_phase(s: &str) -> Phase {
    Phase::parse(s).unwrap_or(Phase::Info)
}

fn parse_level(s: &str) -> Level {
    Level::parse(s).unwrap_or(Level::Info)
}

fn parse_kind(s: &str) -> Option<Kind> {
    match s {
        "event" => Some(Kind::Event),
        "diag" => Some(Kind::Diag),
        _ => None,
    }
}

// ---------------------------------------------------------------------------
// Core operations (no JNI types here)
// ---------------------------------------------------------------------------

fn do_init(
    dir: &str,
    app_id: &str,
    app_version: &str,
    host_name: &str,
    process_tag: &str,
    queue_capacity: jint,
) -> bool {
    let mut guard = core_guard();
    if guard.is_some() {
        return true;
    }
    let cfg = Config {
        dir: PathBuf::from(dir),
        app_id: app_id.to_string(),
        app_version: app_version.to_string(),
        process_tag: process_tag.to_string(),
        min_diag_level: Level::Info,
        enable_event: true,
        enable_diag: true,
        queue_capacity: if queue_capacity < 0 {
            0
        } else {
            queue_capacity as usize
        },
        ..Default::default()
    };
    match Core::open(cfg) {
        Ok(core) => {
            core.install_panic_hook();
            set_host_name(host_name);
            *guard = Some(core);
            true
        }
        Err(_) => false,
    }
}

fn do_event(action: &str, phase: &str, message: &str, fields: &str) -> bool {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return false,
    };
    let phase = parse_phase(phase);
    let action = truncate_utf8(action, LIMIT_ACTION);
    let message = truncate_utf8(message, LIMIT_MESSAGE);
    let fields = normalize_fields(fields, LIMIT_FIELDS);
    core.event(&action, phase, &message, &fields).is_ok()
}

fn do_diag(level: &str, target: &str, message: &str, fields: &str) -> bool {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return false,
    };
    let level = parse_level(level);
    let target = truncate_utf8(target, LIMIT_ACTION);
    let message = truncate_utf8(message, LIMIT_MESSAGE);
    let fields = normalize_fields(fields, LIMIT_FIELDS);
    core.diag(level, &target, &message, &fields).is_ok()
}

fn build_query(
    kind: &str,
    min_level: &str,
    action_prefix: &str,
    keyword: &str,
    cursor: &str,
    limit: jint,
    newest_first: bool,
) -> Query {
    Query {
        kind: parse_kind(kind),
        min_level: Level::parse(min_level),
        max_level: None,
        from_ns: 0,
        to_ns: 0,
        action_prefix: action_prefix.to_string(),
        keyword: keyword.to_string(),
        session: None,
        cursor: if cursor.is_empty() {
            None
        } else {
            Some(cursor.to_string())
        },
        limit: clamp_limit(limit),
        order: if newest_first {
            Order::NewestFirst
        } else {
            Order::OldestFirst
        },
    }
}

fn do_query(
    kind: &str,
    min_level: &str,
    action_prefix: &str,
    keyword: &str,
    cursor: &str,
    limit: jint,
    newest_first: bool,
) -> String {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return not_init_query(),
    };
    let q = build_query(
        kind,
        min_level,
        action_prefix,
        keyword,
        cursor,
        limit,
        newest_first,
    );
    match core.query(&q) {
        Ok(page) => page.to_json(),
        Err(e) => query_error_json(&e.to_string()),
    }
}

fn do_recent(limit: jint, keyword: &str) -> String {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return not_init_query(),
    };
    let q = Query {
        limit: clamp_limit(limit),
        keyword: keyword.to_string(),
        order: Order::NewestFirst,
        ..Default::default()
    };
    match core.query(&q) {
        Ok(page) => page.to_json(),
        Err(e) => query_error_json(&e.to_string()),
    }
}

fn stats_not_init() -> String {
    r#"{"error":"not_initialized","records":0,"bytes":0,"segments":0,"dropped":0,"oldest_ns":0,"newest_ns":0,"queued":0,"failed_writes":0,"last_failure":"none","last_failure_ns":0,"dir":""}"#.to_string()
}

fn stats_error(err: &str) -> String {
    format!(
        r#"{{"error":{},"records":0,"bytes":0,"segments":0,"dropped":0,"oldest_ns":0,"newest_ns":0,"queued":0,"failed_writes":0,"last_failure":"none","last_failure_ns":0,"dir":""}}"#,
        json_string(err)
    )
}

fn do_stats() -> String {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return stats_not_init(),
    };
    let stats = match core.stats() {
        Ok(s) => s,
        Err(e) => return stats_error(&e.to_string()),
    };
    let health = core.health();
    let dir = core.dir().display().to_string();
    format!(
        "{{\"records\":{},\"bytes\":{},\"segments\":{},\"dropped\":{},\"oldest_ns\":{},\"newest_ns\":{},\"queued\":{},\"failed_writes\":{},\"last_failure\":{},\"last_failure_ns\":{},\"dir\":{}}}",
        stats.records,
        stats.bytes,
        stats.segments,
        stats.dropped,
        stats.oldest_ns,
        stats.newest_ns,
        health.queued,
        health.dropped,
        json_string(health.last_failure),
        health.last_failure_ns,
        json_string(&dir)
    )
}

fn do_export_default(host_arg: &str) -> String {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return r#"{"ok":false,"error":"not_initialized"}"#.to_string(),
    };
    let host = if !host_arg.is_empty() {
        host_arg.to_string()
    } else {
        let h = host_name();
        if h.is_empty() {
            "EGUI".to_string()
        } else {
            h
        }
    };
    match core.export_default(&Query::default(), &host) {
        Ok((path, count)) => format!(
            "{{\"ok\":true,\"path\":{},\"count\":{}}}",
            json_string(&path.display().to_string()),
            count
        ),
        Err(e) => format!("{{\"ok\":false,\"error\":{}}}", json_string(&e.to_string())),
    }
}

fn do_flush() -> bool {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return true,
    };
    core.flush().is_ok()
}

fn do_clear() -> String {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return r#"{"ok":false,"error":"not_initialized"}"#.to_string(),
    };
    match core.clear(0) {
        Ok(n) => format!("{{\"ok\":true,\"removed\":{n}}}"),
        Err(e) => format!("{{\"ok\":false,\"error\":{}}}", json_string(&e.to_string())),
    }
}

fn do_close() -> bool {
    // Stop the MCP server first so it cannot keep holding an old Core clone
    // after the writer is torn down.
    do_stop_mcp();
    let mut guard = core_guard();
    if let Some(core) = guard.as_ref() {
        let _ = core.flush();
    }
    *guard = None;
    true
}

fn do_start_mcp(preferred: jint) -> jint {
    if let Some(handle) = mcp_state_guard().as_ref() {
        return handle.port() as jint;
    }
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return -1,
    };
    if preferred < 0 || preferred > 65535 {
        return -3;
    }
    match mcp::start(core.clone(), preferred as u16) {
        Ok(handle) => {
            let port = handle.port();
            let _ = core.event(
                "mcp.start",
                Phase::Info,
                "mcp server started",
                &format!("{{\"port\":{port},\"host\":\"127.0.0.1\",\"preferred_port\":{preferred}}}"),
            );
            *mcp_state_guard() = Some(handle);
            port as jint
        }
        Err(e) => {
            let _ = core.event(
                "mcp.start_failed",
                Phase::Fail,
                "mcp server failed to start",
                &format!(
                    "{{\"preferred_port\":{preferred},\"error\":{}}}",
                    json_string(&e.to_string())
                ),
            );
            -2
        }
    }
}

fn do_stop_mcp() -> bool {
    let handle = mcp_state_guard().take();
    if let Some(handle) = handle {
        let port = handle.port();
        handle.stop();
        if let Some(core) = core_guard().as_ref() {
            let _ = core.event(
                "mcp.stop",
                Phase::End,
                "mcp server stopped",
                &format!("{{\"host\":\"127.0.0.1\",\"port\":{port}}}"),
            );
        }
    }
    true
}

fn do_mcp_port() -> jint {
    mcp_state_guard()
        .as_ref()
        .map(|h| h.port() as jint)
        .unwrap_or(0)
}

fn do_environment() -> String {
    let core = match core_guard().as_ref() {
        Some(c) => c.clone(),
        None => return r#"{"error":"not_initialized"}"#.to_string(),
    };
    match core.environment() {
        Ok(text) => format!("{{\"ok\":true,\"environment\":{}}}", json_string(&text)),
        Err(e) => format!("{{\"error\":{}}}", json_string(&e.to_string())),
    }
}

// ---------------------------------------------------------------------------
// JNI glue
// ---------------------------------------------------------------------------

fn java_string(env: &mut JNIEnv, s: JString) -> Option<String> {
    env.get_string(&s).ok().map(Into::into)
}

fn return_string(env: &mut JNIEnv, value: String) -> jstring {
    env.new_string(value)
        .map(|js| js.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeInit<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    dir: JString<'local>,
    app_id: JString<'local>,
    app_version: JString<'local>,
    host_name: JString<'local>,
    process_tag: JString<'local>,
    queue_capacity: jint,
) -> jboolean {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let dir = match java_string(&mut env, dir) {
            Some(v) => v,
            None => return false,
        };
        let app_id = match java_string(&mut env, app_id) {
            Some(v) => v,
            None => return false,
        };
        let app_version = match java_string(&mut env, app_version) {
            Some(v) => v,
            None => return false,
        };
        let host_name = match java_string(&mut env, host_name) {
            Some(v) => v,
            None => return false,
        };
        let process_tag = match java_string(&mut env, process_tag) {
            Some(v) => v,
            None => return false,
        };
        do_init(&dir, &app_id, &app_version, &host_name, &process_tag, queue_capacity)
    }));
    (result.unwrap_or(false)) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeEvent<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    action: JString<'local>,
    phase: JString<'local>,
    message: JString<'local>,
    fields: JString<'local>,
) -> jboolean {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let action = match java_string(&mut env, action) {
            Some(v) => v,
            None => return false,
        };
        let phase = match java_string(&mut env, phase) {
            Some(v) => v,
            None => return false,
        };
        let message = match java_string(&mut env, message) {
            Some(v) => v,
            None => return false,
        };
        let fields = match java_string(&mut env, fields) {
            Some(v) => v,
            None => return false,
        };
        do_event(&action, &phase, &message, &fields)
    }));
    (result.unwrap_or(false)) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeDiag<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    level: JString<'local>,
    target: JString<'local>,
    message: JString<'local>,
    fields: JString<'local>,
) -> jboolean {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let level = match java_string(&mut env, level) {
            Some(v) => v,
            None => return false,
        };
        let target = match java_string(&mut env, target) {
            Some(v) => v,
            None => return false,
        };
        let message = match java_string(&mut env, message) {
            Some(v) => v,
            None => return false,
        };
        let fields = match java_string(&mut env, fields) {
            Some(v) => v,
            None => return false,
        };
        do_diag(&level, &target, &message, &fields)
    }));
    (result.unwrap_or(false)) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeQuery<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    kind: JString<'local>,
    min_level: JString<'local>,
    action_prefix: JString<'local>,
    keyword: JString<'local>,
    cursor: JString<'local>,
    limit: jint,
    newest_first: jboolean,
) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let kind = match java_string(&mut env, kind) {
            Some(v) => v,
            None => return String::new(),
        };
        let min_level = match java_string(&mut env, min_level) {
            Some(v) => v,
            None => return String::new(),
        };
        let action_prefix = match java_string(&mut env, action_prefix) {
            Some(v) => v,
            None => return String::new(),
        };
        let keyword = match java_string(&mut env, keyword) {
            Some(v) => v,
            None => return String::new(),
        };
        let cursor = match java_string(&mut env, cursor) {
            Some(v) => v,
            None => return String::new(),
        };
        do_query(
            &kind,
            &min_level,
            &action_prefix,
            &keyword,
            &cursor,
            limit,
            newest_first != 0,
        )
    }));
    let json = result.unwrap_or_else(|_| query_error_json("panic"));
    return_string(&mut env, json)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeRecent<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    limit: jint,
    keyword: JString<'local>,
) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let keyword = match java_string(&mut env, keyword) {
            Some(v) => v,
            None => return String::new(),
        };
        do_recent(limit, &keyword)
    }));
    let json = result.unwrap_or_else(|_| query_error_json("panic"));
    return_string(&mut env, json)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeStats<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_stats()));
    let json = result.unwrap_or_else(|_| stats_error("panic"));
    return_string(&mut env, json)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeExportDefault<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    host_name: JString<'local>,
) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let host_name = match java_string(&mut env, host_name) {
            Some(v) => v,
            None => return String::new(),
        };
        do_export_default(&host_name)
    }));
    let json = result.unwrap_or_else(|_| r#"{"ok":false,"error":"panic"}"#.to_string());
    return_string(&mut env, json)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeFlush<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jboolean {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_flush()));
    (result.unwrap_or(false)) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeClear<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_clear()));
    let json = result.unwrap_or_else(|_| r#"{"ok":false,"error":"panic"}"#.to_string());
    return_string(&mut env, json)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeClose<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jboolean {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_close()));
    (result.unwrap_or(false)) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeEnvironment<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_environment()));
    let json = result.unwrap_or_else(|_| r#"{"error":"panic"}"#.to_string());
    return_string(&mut env, json)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeStartMcp<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
    preferred_port: jint,
) -> jint {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_start_mcp(preferred_port)));
    result.unwrap_or(-2)
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeStopMcp<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jboolean {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_stop_mcp()));
    (result.unwrap_or(false)) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_elegantgeek_egui_app_log_EgLogNative_nativeMcpPort<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jint {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| do_mcp_port()));
    result.unwrap_or(0)
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn phase_parsing() {
        assert_eq!(parse_phase("start"), Phase::Start);
        assert_eq!(parse_phase("end"), Phase::End);
        assert_eq!(parse_phase("fail"), Phase::Fail);
        assert_eq!(parse_phase("info"), Phase::Info);
        assert_eq!(parse_phase("none"), Phase::None);
        assert_eq!(parse_phase(""), Phase::None);
        assert_eq!(parse_phase("bogus"), Phase::Info);
    }

    #[test]
    fn level_parsing() {
        assert_eq!(parse_level("trace"), Level::Trace);
        assert_eq!(parse_level("debug"), Level::Debug);
        assert_eq!(parse_level("info"), Level::Info);
        assert_eq!(parse_level("warn"), Level::Warn);
        assert_eq!(parse_level("error"), Level::Error);
        assert_eq!(parse_level("fatal"), Level::Fatal);
        assert_eq!(parse_level("bogus"), Level::Info);
    }

    #[test]
    fn kind_parsing() {
        assert_eq!(parse_kind("event"), Some(Kind::Event));
        assert_eq!(parse_kind("diag"), Some(Kind::Diag));
        assert_eq!(parse_kind(""), None);
        assert_eq!(parse_kind("both"), None);
    }

    #[test]
    fn truncate_utf8_keeps_boundary() {
        let s = "你好hello世界";
        let out = truncate_utf8(s, 5);
        assert!(std::str::from_utf8(out.as_bytes()).is_ok());
        assert!(out.len() <= 5);
        assert!(s.starts_with(&out));
        assert_eq!(truncate_utf8("abc", 10), "abc");
    }

    #[test]
    fn fields_normalization() {
        assert_eq!(normalize_fields("", 100), "{}");
        assert_eq!(normalize_fields("   ", 100), "{}");
        assert_eq!(normalize_fields("not-json", 100), "{}");
        assert_eq!(normalize_fields(r#"{"a":1}"#, 100), r#"{"a":1}"#);
    }

    #[test]
    fn json_string_escapes() {
        assert_eq!(json_string("a\"b\\c"), r#""a\"b\\c""#);
        assert_eq!(json_string("line\nbreak"), r#""line\nbreak""#);
        assert_eq!(json_string("tab\tx"), r#""tab\tx""#);
    }

    #[test]
    fn limit_clamp() {
        assert_eq!(clamp_limit(0), 1);
        assert_eq!(clamp_limit(-5), 1);
        assert_eq!(clamp_limit(300), 300);
        assert_eq!(clamp_limit(10_000), 500);
    }
}
