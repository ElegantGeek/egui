//! Embedded read-only MCP server for the EGUI log plugin.
//!
//! The handler reads from the in-process [`eglc::Core`] (cloned per request
//! factory) instead of scanning a directory. It exposes five read-only
//! tools over a Streamable HTTP single endpoint bound to `127.0.0.1` only;
//! no stdio transport and never a wildcard bind.

use std::collections::{BTreeMap, BTreeSet};
use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration;

use eglc::{Core, Kind, Level, Order, Query, Record};
use rmcp::handler::server::router::tool::ToolRouter;
use rmcp::handler::server::wrapper::Parameters;
use rmcp::model::{CallToolResult, ContentBlock, Implementation, ServerCapabilities, ServerConfig};
use rmcp::transport::streamable_http_server::{
    StreamableHttpServerConfig, StreamableHttpService,
    session::local::LocalSessionManager,
};
use rmcp::{ErrorData as McpError, ServerHandler, schemars, tool, tool_handler, tool_router};
use serde::Deserialize;
use serde_json::{json, Value};

/// Read-only shared filters mapped 1:1 onto the EGLC `Query` record filters.
#[derive(Debug, Default, Clone)]
pub struct Filters {
    /// Stream: `"event"` (audit) or `"diag"` (diagnostics); omit for both.
    pub kind: Option<String>,
    /// Minimum severity: trace|debug|info|warn|error|fatal.
    pub min_level: Option<String>,
    /// Maximum severity: trace|debug|info|warn|error|fatal.
    pub max_level: Option<String>,
    /// Inclusive lower bound, unix nanoseconds; 0/omit = unbounded.
    pub from_ns: Option<u64>,
    /// Inclusive upper bound, unix nanoseconds; 0/omit = unbounded.
    pub to_ns: Option<u64>,
    /// Case-sensitive prefix match on the action name.
    pub action_prefix: Option<String>,
    /// Case-insensitive substring over action, message, fields and file.
    pub keyword: Option<String>,
    /// Exact session correlation id.
    pub session: Option<String>,
    /// Opaque cursor from a previous page's `next_cursor`.
    pub cursor: Option<String>,
    /// Page direction: `"oldest"` or `"newest"`.
    pub order: Option<String>,
}

/// Parameters for the `triage` tool.
#[derive(Debug, Deserialize, schemars::JsonSchema)]
pub struct TriageParams {
    /// How many of the newest records to scan for fatal/error/warn
    /// (1..=500, default 50). The effective scan window is at least 500.
    pub limit: Option<usize>,
}

/// Parameters for the `query_logs` tool.
#[derive(Debug, Deserialize, schemars::JsonSchema)]
pub struct QueryLogsParams {
    /// Stream filter: `"event"` or `"diag"`; omit for both streams.
    pub kind: Option<String>,
    /// Minimum severity: trace|debug|info|warn|error|fatal.
    pub min_level: Option<String>,
    /// Maximum severity: trace|debug|info|warn|error|fatal.
    pub max_level: Option<String>,
    /// Inclusive lower bound, unix nanoseconds; 0/omit = unbounded.
    pub from_ns: Option<u64>,
    /// Inclusive upper bound, unix nanoseconds; 0/omit = unbounded.
    pub to_ns: Option<u64>,
    /// Case-sensitive prefix match on the action name.
    pub action_prefix: Option<String>,
    /// Case-insensitive substring over action, message, fields and file.
    pub keyword: Option<String>,
    /// Exact session correlation id.
    pub session: Option<String>,
    /// Opaque cursor from a previous page's `next_cursor`.
    pub cursor: Option<String>,
    /// Records per page (1..=10000, default 200).
    pub limit: Option<usize>,
    /// Page direction: `"oldest"` (default) or `"newest"`.
    pub order: Option<String>,
}

impl QueryLogsParams {
    fn filters(&self) -> Filters {
        Filters {
            kind: self.kind.clone(),
            min_level: self.min_level.clone(),
            max_level: self.max_level.clone(),
            from_ns: self.from_ns,
            to_ns: self.to_ns,
            action_prefix: self.action_prefix.clone(),
            keyword: self.keyword.clone(),
            session: self.session.clone(),
            cursor: self.cursor.clone(),
            order: self.order.clone(),
        }
    }
}

/// Parameters for the `sessions` tool.
#[derive(Debug, Deserialize, schemars::JsonSchema)]
pub struct SessionsParams {
    /// Records to scan for session aggregation (1..=10000, default 5000).
    pub limit: Option<usize>,
}

/// Parameters for the `stats` tool (no arguments).
#[derive(Debug, Default, Deserialize, schemars::JsonSchema)]
pub struct StatsParams {}

/// Parameters for the `share_logs` tool.
#[derive(Debug, Deserialize, schemars::JsonSchema)]
pub struct ShareLogsParams {
    /// Stream filter: `"event"` or `"diag"`; omit for both streams.
    pub kind: Option<String>,
    /// Minimum severity: trace|debug|info|warn|error|fatal.
    pub min_level: Option<String>,
    /// Maximum severity: trace|debug|info|warn|error|fatal.
    pub max_level: Option<String>,
    /// Inclusive lower bound, unix nanoseconds; 0/omit = unbounded.
    pub from_ns: Option<u64>,
    /// Inclusive upper bound, unix nanoseconds; 0/omit = unbounded.
    pub to_ns: Option<u64>,
    /// Case-sensitive prefix match on the action name.
    pub action_prefix: Option<String>,
    /// Case-insensitive substring over action, message, fields and file.
    pub keyword: Option<String>,
    /// Exact session correlation id.
    pub session: Option<String>,
    /// Opaque cursor from a previous page's `next_cursor`.
    pub cursor: Option<String>,
    /// Records to share (1..=1000, default 200).
    pub limit: Option<usize>,
    /// Page direction: `"oldest"` (default) or `"newest"`.
    pub order: Option<String>,
    /// Host name stem for the suggested export file name (default `"EGUI"`).
    pub host: Option<String>,
    /// In-memory JSONL byte cap (4096..=2_000_000, default 200_000).
    pub max_bytes: Option<usize>,
}

impl ShareLogsParams {
    fn filters(&self) -> Filters {
        Filters {
            kind: self.kind.clone(),
            min_level: self.min_level.clone(),
            max_level: self.max_level.clone(),
            from_ns: self.from_ns,
            to_ns: self.to_ns,
            action_prefix: self.action_prefix.clone(),
            keyword: self.keyword.clone(),
            session: self.session.clone(),
            cursor: self.cursor.clone(),
            order: self.order.clone(),
        }
    }
}

/// Parsed session aggregate built from scanned records.
#[derive(Debug, Default)]
struct SessionAgg {
    label: String,
    records: u64,
    errors: u64,
    fatal: u64,
    warnings: u64,
    start_ns: u64,
    end_ns: u64,
    last_ns: u64,
    finished: bool,
}

/// In-process EGLC handler. Cloneable; each request factory gets a fresh
/// clone sharing the same writer and sequence.
#[derive(Clone)]
pub struct LogMcp {
    tool_router: ToolRouter<Self>,
    core: Core,
}

impl LogMcp {
    pub fn new(core: Core) -> Self {
        Self {
            tool_router: Self::tool_router(),
            core,
        }
    }
}

#[tool_router]
impl LogMcp {
    #[tool(description = "One-call triage of the newest fatal/error/warn records in the in-process EGLC core: severity counts, latest fatal/error lines, sessions with errors and a verdict. Read-only; does not write or prune logs.")]
    fn triage(
        &self,
        Parameters(p): Parameters<TriageParams>,
    ) -> Result<CallToolResult, McpError> {
        let stats = match self.core.stats() {
            Ok(s) => s,
            Err(e) => return Ok(tool_fail(format!("stats read failed: {e}"))),
        };
        let health = self.core.health();

        let requested = p.limit.unwrap_or(50).clamp(1, 500);
        let scan_limit = requested.max(500).min(1000);
        let q = Query {
            limit: scan_limit,
            order: Order::NewestFirst,
            ..Query::default()
        };
        let page = match self.core.query(&q) {
            Ok(page) => page,
            Err(e) => return Ok(tool_fail(format!("query failed: {e}"))),
        };

        let mut fatal = 0usize;
        let mut error = 0usize;
        let mut warn = 0usize;
        let mut fatal_lines: Vec<Value> = Vec::new();
        let mut error_lines: Vec<Value> = Vec::new();
        let mut error_sessions: BTreeSet<String> = BTreeSet::new();

        for r in &page.items {
            match r.level {
                Level::Fatal => {
                    fatal += 1;
                    if fatal_lines.len() < 5 {
                        fatal_lines.push(line_json(r, 300));
                    }
                }
                Level::Error => {
                    error += 1;
                    if error_lines.len() < 8 {
                        error_lines.push(line_json(r, 300));
                    }
                    if !r.session.is_empty() {
                        error_sessions.insert(r.session.clone());
                    }
                }
                Level::Warn => warn += 1,
                _ => {}
            }
        }

        let verdict = if fatal > 0 {
            "fatal records present; read those first, then the session that produced them."
        } else if error > 0 {
            "no fatal, but errors present; inspect the newest error and its session."
        } else {
            "no fatal/error in the scanned window; widen the limit or query by keyword."
        };

        let result = json!({
            "segments": stats.segments,
            "bytes": stats.bytes,
            "records": stats.records,
            "window_scanned": page.items.len(),
            "fatal": fatal,
            "error": error,
            "warn": warn,
            "fatal_lines": fatal_lines,
            "error_lines": error_lines,
            "sessions_with_errors": error_sessions.into_iter().collect::<Vec<_>>(),
            "queued": health.queued,
            "dropped": health.dropped,
            "verdict": verdict,
        });
        Ok(CallToolResult::success(vec![ContentBlock::text(result.to_string())]))
    }

    #[tool(description = "Query EGLC records with native filters (stream, level, time range, action prefix, keyword, session, cursor) and a stable cursor. Returns the page JSON as-is: items, count, has_more, next_cursor. Read-only.")]
    fn query_logs(
        &self,
        Parameters(p): Parameters<QueryLogsParams>,
    ) -> Result<CallToolResult, McpError> {
        let q = build_query(&p.filters(), p.limit, 200, 10000, Order::OldestFirst)?;
        let page = match self.core.query(&q) {
            Ok(page) => page,
            Err(e) => return Ok(tool_fail(format!("query failed: {e}"))),
        };
        Ok(CallToolResult::success(vec![ContentBlock::text(page.to_json())]))
    }

    #[tool(description = "Aggregate recent records by session: label, record/error/fatal/warning counts, start/end timestamps, duration and finished flag. Sorted newest first. An empty result is not an error. Read-only.")]
    fn sessions(
        &self,
        Parameters(p): Parameters<SessionsParams>,
    ) -> Result<CallToolResult, McpError> {
        let scan = p.limit.unwrap_or(5000).clamp(1, 10000);
        let q = Query {
            limit: scan,
            order: Order::OldestFirst,
            ..Query::default()
        };
        let page = match self.core.query(&q) {
            Ok(page) => page,
            Err(e) => return Ok(tool_fail(format!("query failed: {e}"))),
        };

        let sessions = aggregate_sessions(&page.items);
        let truncated = sessions.len() > scan;
        let result = json!({
            "scanned": page.items.len(),
            "truncated": truncated,
            "sessions": sessions,
        });
        Ok(CallToolResult::success(vec![ContentBlock::text(result.to_string())]))
    }

    #[tool(description = "Whole-core statistics: record count, byte size, segment count, dropped count, time coverage, plus queued and failed-write health counters. Read-only.")]
    fn stats(
        &self,
        Parameters(_p): Parameters<StatsParams>,
    ) -> Result<CallToolResult, McpError> {
        let st = match self.core.stats() {
            Ok(s) => s,
            Err(e) => return Ok(tool_fail(format!("stats read failed: {e}"))),
        };
        let health = self.core.health();
        let result = json!({
            "records": st.records,
            "bytes": st.bytes,
            "segments": st.segments,
            "dropped": st.dropped,
            "oldest_ns": st.oldest_ns,
            "newest_ns": st.newest_ns,
            "queued": health.queued,
            "failed_writes": health.failed_writes,
            "tz_offset_min": 480,
        });
        Ok(CallToolResult::success(vec![ContentBlock::text(result.to_string())]))
    }

    #[tool(description = "Share matching records as in-memory JSONL text; no file is written. suggested_filename follows the canonical EGLC export naming. Output is capped at max_bytes on UTF-8 boundaries, preferring whole lines. Read-only.")]
    fn share_logs(
        &self,
        Parameters(p): Parameters<ShareLogsParams>,
    ) -> Result<CallToolResult, McpError> {
        let q = build_query(&p.filters(), p.limit, 200, 1000, Order::OldestFirst)?;
        let page = match self.core.query(&q) {
            Ok(page) => page,
            Err(e) => return Ok(tool_fail(format!("query failed: {e}"))),
        };

        let max_bytes = p.max_bytes.unwrap_or(200_000).clamp(4096, 2_000_000);
        let host = p.host.clone().unwrap_or_else(|| "EGUI".to_string());
        let suggested_filename = eglc::export_file_name(&host, eglc::now_ns(), 480);

        let (jsonl, truncated, records) = pack_jsonl(&page.items, max_bytes);
        let result = json!({
            "suggested_filename": suggested_filename,
            "records": records,
            "truncated": truncated,
            "has_more": page.has_more,
            "next_cursor": page.next_cursor,
            "jsonl": jsonl,
        });
        Ok(CallToolResult::success(vec![ContentBlock::text(result.to_string())]))
    }
}

#[tool_handler(router = self.tool_router)]
impl ServerHandler for LogMcp {
    fn get_info(&self) -> ServerConfig {
        ServerConfig::new(ServerCapabilities::builder().enable_tools().build())
            .with_server_info(Implementation::new("egui-log-mcp", env!("CARGO_PKG_VERSION")))
            .with_instructions(
                "EGUI log plugin embedded read-only MCP server, listening on 127.0.0.1 only. Tools never write, create or prune the log directory. Call triage first after a failure; use query_logs for follow-up.",
            )
    }
}

// ---------------------------------------------------------------------------
// Query building / parsing
// ---------------------------------------------------------------------------

/// Build an EGLC `Query` from shared filters, validating string enums.
fn build_query(
    f: &Filters,
    limit: Option<usize>,
    default_limit: usize,
    limit_max: usize,
    default_order: Order,
) -> Result<Query, McpError> {
    let kind = match &f.kind {
        Some(s) => Some(parse_kind(s)?),
        None => None,
    };
    let min_level = match &f.min_level {
        Some(s) => Some(parse_level(s)?),
        None => None,
    };
    let max_level = match &f.max_level {
        Some(s) => Some(parse_level(s)?),
        None => None,
    };
    let order = match &f.order {
        Some(s) => parse_order(s)?,
        None => default_order,
    };
    let limit = limit.unwrap_or(default_limit).clamp(1, limit_max);

    Ok(Query {
        kind,
        min_level,
        max_level,
        from_ns: f.from_ns.unwrap_or(0),
        to_ns: f.to_ns.unwrap_or(0),
        action_prefix: f.action_prefix.clone().unwrap_or_default(),
        keyword: f.keyword.clone().unwrap_or_default(),
        session: f.session.clone().filter(|s| !s.is_empty()),
        cursor: f.cursor.clone().filter(|s| !s.is_empty()),
        limit,
        order,
    })
}

fn parse_kind(s: &str) -> Result<Kind, McpError> {
    match s {
        "event" => Ok(Kind::Event),
        "diag" => Ok(Kind::Diag),
        other => Err(McpError::invalid_params(
            format!("unknown kind: {other}; use event or diag"),
            None,
        )),
    }
}

fn parse_level(s: &str) -> Result<Level, McpError> {
    Level::parse(s).ok_or_else(|| {
        McpError::invalid_params(format!("unknown level: {s}"), None)
    })
}

fn parse_order(s: &str) -> Result<Order, McpError> {
    match s {
        "oldest" => Ok(Order::OldestFirst),
        "newest" => Ok(Order::NewestFirst),
        other => Err(McpError::invalid_params(
            format!("unknown order: {other}; use oldest or newest"),
            None,
        )),
    }
}

/// Tool-level failure: caller-visible `isError` result, not a protocol error.
fn tool_fail(message: String) -> CallToolResult {
    CallToolResult::error(vec![ContentBlock::text(message)])
}

/// Compact one-line summary record for triage output.
fn line_json(r: &Record, msg_cap: usize) -> Value {
    let mut message = r.message.clone();
    truncate_chars(&mut message, msg_cap);
    json!({
        "ts_ns": r.ts_ns,
        "level": r.level.as_str(),
        "phase": r.phase.as_str(),
        "action": r.action,
        "message": message,
        "session": r.session,
    })
}

/// Aggregate records by non-empty session id, newest-first by end/start time.
fn aggregate_sessions(records: &[Record]) -> Vec<Value> {
    let mut map: BTreeMap<String, SessionAgg> = BTreeMap::new();
    for r in records {
        if r.session.is_empty() {
            continue;
        }
        let agg = map.entry(r.session.clone()).or_default();
        agg.records += 1;
        if r.level >= Level::Error {
            agg.errors += 1;
        }
        if r.level == Level::Fatal {
            agg.fatal += 1;
        }
        if r.level == Level::Warn {
            agg.warnings += 1;
        }
        agg.last_ns = agg.last_ns.max(r.ts_ns);
        if r.action == "session.start" {
            agg.label = r.message.clone();
            agg.start_ns = r.ts_ns;
        } else if r.action == "session.end" {
            agg.end_ns = r.ts_ns;
            agg.finished = true;
        }
    }

    let mut list: Vec<(String, SessionAgg)> = map.into_iter().collect();
    list.sort_by(|a, b| {
        let ka = if a.1.end_ns > 0 { a.1.end_ns } else { a.1.start_ns };
        let kb = if b.1.end_ns > 0 { b.1.end_ns } else { b.1.start_ns };
        kb.cmp(&ka)
    });

    list.into_iter()
        .map(|(id, a)| {
            json!({
                "session": id,
                "label": a.label,
                "records": a.records,
                "errors": a.errors,
                "fatal": a.fatal,
                "warnings": a.warnings,
                "start_ns": a.start_ns,
                "end_ns": a.end_ns,
                "last_ns": a.last_ns,
                "duration_ns": if a.end_ns > a.start_ns { a.end_ns - a.start_ns } else { 0 },
                "finished": a.finished,
            })
        })
        .collect()
}

/// Pack records into JSONL text capped at `max_bytes`, preferring whole lines.
/// Returns `(jsonl, truncated, emitted_records)`.
fn pack_jsonl(items: &[Record], max_bytes: usize) -> (String, bool, usize) {
    let mut out = String::new();
    let mut used = 0usize;
    let mut emitted = 0usize;
    let mut truncated = false;

    for r in items {
        let mut line = r.to_json_line();
        line.push('\n');
        let line_bytes = line.len();
        if used + line_bytes > max_bytes && emitted > 0 {
            truncated = true;
            break;
        }
        if line_bytes > max_bytes {
            let cut = cut_char_boundary(&line, max_bytes);
            out.push_str(&line[..cut]);
            out.push('\n');
            truncated = true;
            emitted += 1;
            break;
        }
        used += line_bytes;
        out.push_str(&line);
        emitted += 1;
    }

    // `truncated` reports the byte cap only; pagination continuation is
    // carried separately by `has_more` from the source `Page`.
    if emitted < items.len() {
        truncated = true;
    }
    (out, truncated, emitted)
}

/// Largest byte index <= `max` that sits on a UTF-8 char boundary.
fn cut_char_boundary(s: &str, max: usize) -> usize {
    let mut b = max.min(s.len());
    while b > 0 && !s.is_char_boundary(b) {
        b -= 1;
    }
    b
}

/// Truncate in characters, keeping a bounded marker instead of breaking UTF-8.
fn truncate_chars(s: &mut String, max: usize) {
    let total = s.chars().count();
    if total > max {
        let kept: String = s.chars().take(max).collect();
        *s = format!("{kept}...(+{total} chars)");
    }
}

// ---------------------------------------------------------------------------
// Server lifecycle handle
// ---------------------------------------------------------------------------

/// Error starting the embedded MCP server.
#[derive(Debug, thiserror::Error)]
pub enum StartError {
    #[error("bind failed: {0}")]
    Bind(#[from] std::io::Error),
    #[error("startup timed out or thread exited before reporting a port")]
    StartupTimeout,
}

/// Handle to the background MCP server. Dropping/stopping shuts down the
/// listener and joins the worker thread.
pub struct McpHandle {
    port: u16,
    stop_tx: Option<tokio::sync::oneshot::Sender<()>>,
    thread: Option<std::thread::JoinHandle<()>>,
}

impl McpHandle {
    /// Actual port the server is listening on (always > 0 once started).
    pub fn port(&self) -> u16 {
        self.port
    }

    /// Send the shutdown signal, join the worker thread (bounded by a short
 /// timeout), and release the state.
    pub fn stop(mut self) {
        if let Some(tx) = self.stop_tx.take() {
            let _ = tx.send(());
        }
        if let Some(thread) = self.thread.take() {
            let (done_tx, done_rx) = std::sync::mpsc::channel::<()>();
            std::thread::spawn(move || {
                let _ = thread.join();
                let _ = done_tx.send(());
            });
            // Bound the graceful wait so the caller's main thread is not held
            // hostage if the runtime lingers.
            let _ = done_rx.recv_timeout(Duration::from_millis(1000));
        }
    }
}

/// Bind `127.0.0.1:preferred`, falling back to an OS ephemeral port when the
/// preferred port is unavailable. `preferred == 0` picks ephemeral directly.
async fn bind_listener(preferred: u16) -> std::io::Result<tokio::net::TcpListener> {
    let preferred_addr = SocketAddr::from(([127, 0, 0, 1], preferred));
    match tokio::net::TcpListener::bind(preferred_addr).await {
        Ok(listener) => Ok(listener),
        Err(e) if preferred != 0 => {
            let fallback = SocketAddr::from(([127, 0, 0, 1], 0));
            tokio::net::TcpListener::bind(fallback).await.map_err(|_| e)
        }
        Err(e) => Err(e),
    }
}

/// Start the embedded MCP server on a dedicated `egui-mcp` thread with its own
/// tokio multi-thread runtime (2 workers). Reports the actual bound port
/// before serving.
pub fn start(core: Core, preferred_port: u16) -> Result<McpHandle, StartError> {
    let (port_tx, port_rx) = std::sync::mpsc::channel::<Result<u16, String>>();
    let (stop_tx, stop_rx) = tokio::sync::oneshot::channel::<()>();

    let thread = std::thread::Builder::new()
        .name("egui-mcp".to_string())
        .spawn(move || {
            let runtime = match tokio::runtime::Builder::new_multi_thread()
                .worker_threads(2)
                .enable_all()
                .build()
            {
                Ok(rt) => rt,
                Err(e) => {
                    let _ = port_tx.send(Err(e.to_string()));
                    return;
                }
            };

            runtime.block_on(async {
                let listener = match bind_listener(preferred_port).await {
                    Ok(l) => l,
                    Err(e) => {
                        let _ = port_tx.send(Err(e.to_string()));
                        return;
                    }
                };
                let port = listener.local_addr().map(|a| a.port()).unwrap_or(0);

                let config = StreamableHttpServerConfig::default()
                    .with_legacy_session_mode(false)
                    .with_json_response(true);
                let service = StreamableHttpService::new(
                    move || Ok(LogMcp::new(core.clone())),
                    Arc::new(LocalSessionManager::default()),
                    config,
                );
                let router = axum::Router::new().route_service("/mcp", service);

                let _ = port_tx.send(Ok(port));

                let _ = axum::serve(listener, router)
                    .with_graceful_shutdown(async move {
                        let _ = stop_rx.await;
                    })
                    .await;
            });
        })?;

    let reported = port_rx
        .recv_timeout(Duration::from_secs(5))
        .map_err(|_| StartError::StartupTimeout)?;
    let port = reported.map_err(|e| StartError::Bind(std::io::Error::other(e)))?;

    Ok(McpHandle {
        port,
        stop_tx: Some(stop_tx),
        thread: Some(thread),
    })
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

#[cfg(test)]
mod tests {
    use super::*;
    use eglc::Phase;

    fn rec(action: &str, level: Level, session: &str, ts: u64, message: &str) -> Record {
        Record {
            seq: 0,
            ts_ns: ts,
            kind: Kind::Event,
            level,
            phase: Phase::Info,
            thread_id: 1,
            line: 0,
            duration_ns: 0,
            action: action.into(),
            message: message.into(),
            fields: "{}".into(),
            file: "test".into(),
            session: session.into(),
        }
    }

    #[test]
    fn parse_enums_accept_valid_and_reject_invalid() {
        assert!(matches!(parse_kind("event"), Ok(Kind::Event)));
        assert!(matches!(parse_kind("diag"), Ok(Kind::Diag)));
        assert!(parse_kind("audit").is_err());
        assert!(matches!(parse_level("fatal"), Ok(Level::Fatal)));
        assert!(matches!(parse_level("warn"), Ok(Level::Warn)));
        assert!(parse_level("verbose").is_err());
        assert!(matches!(parse_order("oldest"), Ok(Order::OldestFirst)));
        assert!(matches!(parse_order("newest"), Ok(Order::NewestFirst)));
        assert!(parse_order("around").is_err());
    }

    #[test]
    fn build_query_clamps_limit_and_keeps_defaults() {
        let filters = Filters::default();
        let q = build_query(&filters, Some(0), 200, 10000, Order::OldestFirst).unwrap();
        assert_eq!(q.limit, 1);
        assert_eq!(q.order, Order::OldestFirst);
        assert_eq!(q.from_ns, 0);

        let q = build_query(&filters, Some(50_000), 200, 10000, Order::NewestFirst).unwrap();
        assert_eq!(q.limit, 10000);
        assert_eq!(q.order, Order::NewestFirst);
    }

    #[test]
    fn aggregate_sessions_groups_counts_and_sorts() {
        let records = vec![
            rec("session.start", Level::Info, "s1", 100, "test"),
            rec("ui.page", Level::Info, "s1", 110, "page"),
            rec("app.crash", Level::Error, "s1", 120, "boom"),
            rec("session.end", Level::Info, "s1", 130, "ok"),
            rec("session.start", Level::Info, "s2", 200, "other"),
            rec("crash", Level::Fatal, "s2", 210, "fatal diag"),
        ];
        let sessions = aggregate_sessions(&records);
        assert_eq!(sessions.len(), 2);
        assert_eq!(sessions[0]["session"], "s2");
        assert_eq!(sessions[0]["records"], 2);
        assert_eq!(sessions[0]["errors"], 1);
        assert_eq!(sessions[0]["fatal"], 1);
        assert_eq!(sessions[0]["finished"], false);
        assert_eq!(sessions[1]["session"], "s1");
        assert_eq!(sessions[1]["records"], 4);
        assert_eq!(sessions[1]["errors"], 1);
        assert_eq!(sessions[1]["label"], "test");
        assert_eq!(sessions[1]["finished"], true);
        assert!(sessions[1]["duration_ns"].as_u64().unwrap() > 0);
    }

    #[test]
    fn pack_jsonl_truncates_on_whole_lines() {
        let records = vec![
            rec("app.start", Level::Info, "", 1, "a"),
            rec("ui.page", Level::Info, "", 2, "b"),
            rec("app.crash", Level::Error, "", 3, "c"),
        ];
        let (jsonl, truncated, emitted) = pack_jsonl(&records, 200_000);
        assert_eq!(emitted, 3);
        assert!(!truncated);
        assert_eq!(jsonl.lines().count(), 3);

        let first = records[0].to_json_line();
        let (jsonl, truncated, emitted) = pack_jsonl(&records, first.len() + 5);
        assert_eq!(emitted, 1);
        assert!(truncated);
        assert_eq!(jsonl.lines().count(), 1);
    }

    #[test]
    fn export_filename_follows_canonical_naming() {
        let name = eglc::export_file_name("EGUI", 1_700_000_000_123_000_000, 480);
        assert_eq!(name, "EGUI-20231115-061320.jsonl");
    }
}
