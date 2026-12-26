//! holo-check <module.js|module.wasm> [--live-popular] [--lang L] [--cmd "word args"]...
//!
//! Loads a converted extension module the way the app does (same crate, same limits), asks it
//! `version` and `sources` without any network, and prints one JSON object. With --live-popular
//! it also sends ONE `popular <lang> 1` over the real network (off by default). With --cmd it
//! sends the given command lines too (network refused unless --live-popular is given).

use holo_ext_js::engine::{parse_feed, parse_sources};
use holo_ext_js::instance::{Code, Instance, Prefs, Setup};
use holo_ext_js::net::{Net, Request, Response, Web};
use holo_ext_js::vm::Limits;
use serde_json::json;
use std::path::PathBuf;
use std::sync::Arc;
use std::time::{Duration, Instant};

struct StderrLog;

impl log::Log for StderrLog {
    fn enabled(&self, m: &log::Metadata) -> bool {
        !(m.level() > log::Level::Info && (m.target().starts_with("html5ever") || m.target().starts_with("markup5ever")))
    }
    fn log(&self, r: &log::Record) {
        if self.enabled(r.metadata()) {
            eprintln!("[{}] {}", r.level(), r.args());
        }
    }
    fn flush(&self) {}
}

static LOGGER: StderrLog = StderrLog;

struct Offline;

impl Net for Offline {
    fn send(&self, req: &Request) -> Result<Response, String> {
        Err(format!("offline check: refused {} {}", req.method, req.url))
    }
}

/// The real network, and with HOLO_NET_LOG set the reason of every failed request goes to standard error (the module
/// itself only learns "network error"; the app logs the reason at info level).
struct Logged(Web);

impl Net for Logged {
    fn send(&self, req: &Request) -> Result<Response, String> {
        let r = self.0.send(req);
        if let Err(e) = &r {
            if std::env::var_os("HOLO_NET_LOG").is_some() {
                eprintln!("net error for {} {}: {e}", req.method, req.url);
            }
        }
        r
    }
}

/// holo-check --verify-index <index.json>: reads the list with the app's own reader and checks that
/// every entry survives it and that its module file next to the list has the size and checksum.
fn verify_index(path: &str) {
    use holo_ext_js::index;
    use sha2::{Digest, Sha256};
    let bytes = std::fs::read(path).unwrap_or_default();
    let listed = serde_json::from_slice::<serde_json::Value>(&bytes).ok().and_then(|v| v["extensions"].as_array().map(|a| a.len())).unwrap_or(0);
    let base = PathBuf::from(path).parent().map(|p| p.to_path_buf()).unwrap_or_default();
    let mut problems: Vec<String> = Vec::new();
    let is = index::is_index(&bytes);
    let entries = match index::parse(&bytes, "http://list.invalid/index.json") {
        Ok(e) => e,
        Err(e) => {
            problems.push(format!("the app's reader refuses the list: {e}"));
            Vec::new()
        }
    };
    if entries.len() != listed {
        problems.push(format!("the app's reader kept {} of {} entries", entries.len(), listed));
    }
    for e in &entries {
        let name = e.module.rsplit('/').next().unwrap_or("");
        match std::fs::read(base.join(name)) {
            Err(_) => problems.push(format!("{}: module file {name} is missing", e.pkg)),
            Ok(b) => {
                let sha: String = Sha256::digest(&b).iter().map(|x| format!("{x:02x}")).collect();
                if b.len() as u64 != e.size || sha != e.sha256 {
                    problems.push(format!("{}: size or checksum differs from the list", e.pkg));
                }
            }
        }
        if e.runtime > index::MAX_RUNTIME || (e.build != index::BUILD && e.build != index::BUILD_JSC) {
            problems.push(format!("{}: runtime {} / build {} not accepted by the app", e.pkg, e.runtime, e.build));
        }
        if e.sources.is_empty() {
            problems.push(format!("{}: no sources listed", e.pkg));
        }
    }
    print(json!({"is_index": is, "listed": listed, "read_by_app": entries.len(), "problems": problems, "ok": is && problems.is_empty()}));
}

fn main() {
    if std::env::var_os("HOLO_LOG").is_some() {
        let _ = log::set_logger(&LOGGER);
        log::set_max_level(log::LevelFilter::Debug);
    }
    let mut args = std::env::args().skip(1);
    if std::env::args().nth(1).as_deref() == Some("--verify-index") {
        return verify_index(&std::env::args().nth(2).unwrap_or_default());
    }
    let Some(module) = args.next() else {
        eprintln!("usage: holo-check <module.js|module.wasm> [--live-popular] [--lang L] [--cmd \"line\"]...");
        std::process::exit(2);
    };
    let mut live = false;
    let mut stdin_mode = false;
    let mut net_on = false;
    let mut lang: Option<String> = None;
    let mut cmds: Vec<String> = Vec::new();
    while let Some(a) = args.next() {
        match a.as_str() {
            "--live-popular" => live = true,
            // real network for the --cmd lines only (no automatic popular call)
            "--live" => net_on = true,
            "--lang" => lang = args.next(),
            "--cmd" => cmds.extend(args.next()),
            // read command lines from standard input, one answer line (JSON) per command: lets a caller use
            // one answer to build the next command (filters -> search with filters; settings -> setsetting)
            "--stdin" => stdin_mode = true,
            other => {
                eprintln!("unknown argument {other}");
                std::process::exit(2);
            }
        }
    }
    let path = PathBuf::from(&module);
    let code = match Code::map(&path) {
        Ok(c) => c,
        Err(e) => return print(json!({"stage": "load", "error": e})),
    };
    let net: Arc<dyn Net> = if live || net_on { Arc::new(Logged(Web::new(Duration::from_secs(30)))) } else { Arc::new(Offline) };
    let prefs_file = std::env::temp_dir().join(format!("holo-check-{}.prefs", std::process::id()));
    let setup = Setup {
        name: "check".into(),
        code: Arc::new(code),
        limits: Limits::default(),
        net,
        prefs: Prefs::load(prefs_file.clone()),
        thread_stack: 16 << 20,
        max_sleep: Duration::from_secs(10),
        js: Some(Arc::new(holo_ext_js::js::quickjs::QuickJsEngine)),
        js_limits: Default::default(),
        js_module: Some(Arc::new(holo_ext_js::js::quickjs::QuickJsEngine)),
    };
    let t0 = Instant::now();
    let inst = match Instance::start(setup) {
        Ok(i) => i,
        Err(e) => return print(json!({"stage": "load", "error": e})),
    };
    let limit = Duration::from_secs(60);
    let mut out = json!({});
    let t = Instant::now();
    let version = inst.ask("version", limit);
    out["ms_version"] = json!(t.elapsed().as_millis() as u64);
    out["ms_since_start"] = json!(t0.elapsed().as_millis() as u64);
    let version = match version {
        Ok(v) => v,
        Err(e) => {
            // A module that cannot be loaded fails its first command with "couldn't start".
            out["stage"] = json!(if e.contains("couldn't start") { "load" } else { "version" });
            out["error"] = json!(e);
            return print(out);
        }
    };
    out["version"] = json!(version.trim().parse::<u32>().ok());
    let t = Instant::now();
    let sources = inst.ask("sources", limit);
    out["ms_sources"] = json!(t.elapsed().as_millis() as u64);
    let sources = match sources {
        Ok(s) => s,
        Err(e) => {
            out["stage"] = json!("sources");
            out["error"] = json!(e);
            return print(out);
        }
    };
    let list = parse_sources(&sources);
    out["sources"] = json!(list.iter().map(|s| json!({"id": s.id.to_string(), "name": s.name, "lang": s.lang, "latest": s.latest, "site": s.site})).collect::<Vec<_>>());
    out["stage"] = json!("ok");
    if live {
        let l = lang.or_else(|| list.first().map(|s| s.lang.clone())).unwrap_or_else(|| "all".into());
        let t = Instant::now();
        let r = inst.ask(&format!("popular {l} 1"), Duration::from_secs(60));
        let ms = t.elapsed().as_millis() as u64;
        out["live"] = match r {
            Ok(text) => {
                let (titles, more) = parse_feed(&text);
                json!({"lang": l, "ms": ms, "titles": titles.len(), "has_next": more,
                       "first": titles.first().map(|t| t.title.clone()), "ok": !titles.is_empty()})
            }
            Err(e) => json!({"lang": l, "ms": ms, "ok": false, "error": e}),
        };
    }
    if stdin_mode {
        use std::io::{BufRead, Write};
        out["stage"] = json!("ok");
        println!("{out}");
        let _ = std::io::stdout().flush();
        for line in std::io::stdin().lock().lines() {
            let Ok(c) = line else { break };
            if c.is_empty() {
                continue;
            }
            let t = Instant::now();
            let rec = if c.starts_with("image_bytes ") {
                let r = inst.ask_bytes(&c, Duration::from_secs(60));
                let hex = r.as_ref().ok().map(|b| b.iter().map(|x| format!("{x:02x}")).collect::<String>());
                let byte_len = r.as_ref().ok().map(|b| b.len());
                json!({"cmd": c, "ms": t.elapsed().as_millis() as u64, "answer_hex": hex, "byte_len": byte_len, "error": r.err()})
            } else {
                let r = inst.ask(&c, Duration::from_secs(60));
                json!({"cmd": c, "ms": t.elapsed().as_millis() as u64, "answer": r.as_ref().ok(), "error": r.err()})
            };
            println!("{rec}");
            let _ = std::io::stdout().flush();
        }
        let _ = std::fs::remove_file(prefs_file);
        return;
    }
    let mut extra = Vec::new();
    for c in cmds {
        let t = Instant::now();
        if c.starts_with("image_bytes ") {
            let r = inst.ask_bytes(&c, Duration::from_secs(60));
            let hex = r.as_ref().ok().map(|b| b.iter().map(|x| format!("{x:02x}")).collect::<String>());
            let byte_len = r.as_ref().ok().map(|b| b.len());
            extra.push(json!({"cmd": c, "ms": t.elapsed().as_millis() as u64, "answer_hex": hex, "byte_len": byte_len, "error": r.err()}));
        } else {
            let r = inst.ask(&c, Duration::from_secs(60));
            extra.push(json!({"cmd": c, "ms": t.elapsed().as_millis() as u64, "answer": r.as_ref().ok().map(|s| s.chars().take(400000).collect::<String>()), "error": r.err()}));
        }
    }
    if !extra.is_empty() {
        out["commands"] = json!(extra);
    }
    let _ = std::fs::remove_file(prefs_file);
    print(out)
}

fn print(v: serde_json::Value) {
    println!("{v}");
}
