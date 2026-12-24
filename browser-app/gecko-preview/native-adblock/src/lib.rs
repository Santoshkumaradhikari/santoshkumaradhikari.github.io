// Nepal Shield: the bridge between Nepal Browser (GeckoView preview) and Brave's adblock-rust engine.
//
// adblock-rust (https://github.com/brave/adblock-rust) is used as a library under the Mozilla Public License 2.0;
// it is not modified. This bridge is Nepal Browser's own code. The app gives it the filter list files it already
// downloads; nothing here reads the network.
//
// Every answer is small JSON so the Java side stays simple and a missing field always means "nothing to do".

use adblock::lists::{parse_filter, FilterParseError, ParseOptions, ParsedLine};
use adblock::request::Request;
use adblock::resources::{MimeType, PermissionMask, Resource, ResourceType};
use adblock::{Engine, FilterSet};
use std::collections::{HashMap, HashSet};

/// Stand-in files for `$redirect=` rules. They are Nepal Browser's own trivial files (an empty script, a
/// transparent picture, a silent clip); the app ships the same bytes as files in nbext/war/.
pub const RESOURCES_JSON: &str = include_str!("../resources.json");

/// Limits that keep one page from asking for unbounded work.
const MAX_HIDE: usize = 6000;
const MAX_PROCEDURAL: usize = 400;
const MAX_EXCEPTIONS: usize = 4000;
const MAX_CLASSES: usize = 4000;

pub struct Shield {
    engine: Engine,
    redirects: HashMap<String, String>, // data: URL the engine gives -> resource file name
    pub stats: String,
}

fn q(s: &str) -> String {
    serde_json::Value::String(s.to_string()).to_string()
}

fn resources() -> (Vec<Resource>, HashMap<String, String>) {
    let mut out = Vec::new();
    let mut map = HashMap::new();
    let parsed: serde_json::Value = serde_json::from_str(RESOURCES_JSON).unwrap_or(serde_json::Value::Null);
    if let Some(items) = parsed.as_array() {
        for r in items {
            let name = r["name"].as_str().unwrap_or("").to_string();
            let mime = r["kind"]["mime"].as_str().unwrap_or("text/plain");
            let content = r["content"].as_str().unwrap_or("").to_string();
            if name.is_empty() {
                continue;
            }
            let aliases = r["aliases"]
                .as_array()
                .map(|a| a.iter().filter_map(|x| x.as_str().map(String::from)).collect())
                .unwrap_or_default();
            map.insert(format!("data:{};base64,{}", mime, content), name.clone());
            out.push(Resource {
                name,
                aliases,
                kind: ResourceType::Mime(MimeType::from(mime)),
                content,
                dependencies: vec![],
                permission: PermissionMask::default(),
            });
        }
    }
    (out, map)
}

// The engine reads a whole hiding rule as CSS text. Inside a rule such as
// ":has-text(/^Ad \d+$/)" or ":matches-attr(href="/x=[-\w]{290,}/")" that loses every backslash ("\w" becomes "w"),
// so the rule never matches, and a lone quote ends the rule. Before the lists go in, those characters are written as
// a private-use letter, two hex digits and a second one; the answers get them back.
const BACKSLASH: char = '\u{E0F1}';
const QUOTE: char = '\u{E0F2}';
const END: char = '\u{E0F3}';
const TEXT_OPS: [&str; 7] = [":has-text(", ":contains(", ":-abp-contains(", ":matches-attr(", ":matches-path(", ":matches-css(", ":min-text-length("];

fn protect_line(line: &str) -> Option<String> {
    if line.starts_with('!') || !line.contains('#') { return None; }
    let mut out = String::with_capacity(line.len() + 32);
    let (mut rest, mut changed) = (line, false);
    loop {
        let next = TEXT_OPS.iter().filter_map(|op| rest.find(op).map(|i| (i, i + op.len()))).min();
        let Some((_, from)) = next else { break };
        out.push_str(&rest[..from]);
        rest = &rest[from..];
        // The end of the argument: the bracket that closes it, not counting escaped ones.
        let (mut depth, mut escaped, mut end) = (1, false, None);
        for (i, c) in rest.char_indices() {
            if escaped { escaped = false; continue; }
            match c {
                '\\' => escaped = true,
                '(' => depth += 1,
                ')' => { depth -= 1; if depth == 0 { end = Some(i); break; } }
                _ => {}
            }
        }
        let Some(end) = end else { break };
        let arg = &rest[..end];
        let bare_regex = arg.trim_start().starts_with('/');
        let mut it = arg.chars();
        while let Some(c) = it.next() {
            if c == '\\' {
                match it.next() {
                    Some(n) if n.is_ascii() => { out.push_str(&format!("{BACKSLASH}{:02x}{END}", n as u32)); changed = true; }
                    Some(n) => { out.push(c); out.push(n); }
                    None => out.push(c),
                }
            } else if bare_regex && (c == '"' || c == '\'') {
                out.push_str(&format!("{QUOTE}{:02x}{END}", c as u32));
                changed = true;
            } else { out.push(c); }
        }
        rest = &rest[end..];
    }
    if !changed { return None; }
    out.push_str(rest);
    Some(out)
}

fn protect(text: &str) -> String {
    let mut out = String::with_capacity(text.len() + 4096);
    for line in text.lines() {
        match protect_line(line) { Some(l) => out.push_str(&l), None => out.push_str(line) }
        out.push('\n');
    }
    out
}

/// json: the text is itself JSON, so what comes back must be escaped for it.
fn restore(s: &str, json: bool) -> String {
    if !s.contains(END) { return s.to_string(); }
    let mut out = String::with_capacity(s.len());
    let mut it = s.chars();
    while let Some(c) = it.next() {
        if c != BACKSLASH && c != QUOTE { out.push(c); continue; }
        let hex: String = it.by_ref().take_while(|x| *x != END).collect();
        let Some(n) = u32::from_str_radix(&hex, 16).ok().and_then(char::from_u32) else { continue };
        if c == BACKSLASH { out.push_str(if json { "\\\\" } else { "\\" }); }
        if json && (n == '"' || n == '\\') { out.push('\\'); }
        out.push(n);
    }
    out
}

impl Shield {
    fn finish(engine: Engine, stats: String) -> Shield {
        let mut engine = engine;
        let (res, map) = resources();
        engine.use_resources(res);
        Shield { engine, redirects: map, stats }
    }

    /// Builds the engine from filter list texts. Lines the engine cannot use are counted, never fatal.
    pub fn build(lists: &[(String, String)]) -> Shield {
        let started = std::time::Instant::now();
        let mut set = FilterSet::new(false);
        let (mut network, mut cosmetic, mut unsupported, mut bad_network, mut bad_cosmetic) = (0u64, 0u64, 0u64, 0u64, 0u64);
        let mut per_list = Vec::new();
        for (id, text) in lists {
            let text = protect(text);
            let (mut n, mut c, mut u) = (0u64, 0u64, 0u64);
            for line in text.lines() {
                match parse_filter(line, false, ParseOptions::default()) {
                    Ok(ParsedLine::Network(_)) => n += 1,
                    Ok(ParsedLine::Cosmetic(_)) => c += 1,
                    Err(FilterParseError::Network(_)) => { u += 1; bad_network += 1; }
                    Err(FilterParseError::Cosmetic(_)) => { u += 1; bad_cosmetic += 1; }
                    Err(FilterParseError::Unsupported) => u += 1,
                    Err(_) => {}
                }
            }
            network += n;
            cosmetic += c;
            unsupported += u;
            per_list.push(format!("{{\"id\":{},\"network\":{},\"cosmetic\":{},\"unsupported\":{}}}", q(id), n, c, u));
            set.add_filter_list(text, ParseOptions::default());
        }
        let engine = Engine::new_with_filter_set(set);
        let stats = format!(
            "{{\"network\":{},\"cosmetic\":{},\"unsupported\":{},\"badNetwork\":{},\"badCosmetic\":{},\"buildMs\":{},\"lists\":[{}]}}",
            network, cosmetic, unsupported, bad_network, bad_cosmetic, started.elapsed().as_millis(), per_list.join(",")
        );
        Shield::finish(engine, stats)
    }

    /// Reloads an engine saved with `save`. The stats saved next to it are given back by the caller.
    pub fn load(data: &[u8], stats: String) -> Option<Shield> {
        let mut engine = Engine::default();
        engine.deserialize(data).ok()?;
        Some(Shield::finish(engine, stats))
    }

    pub fn save(&self) -> Vec<u8> {
        self.engine.serialize()
    }

    /// One request: {"m":matched,"b":block,"i":important,"x":exception,"r":redirect file,"u":rewritten URL}.
    pub fn check(&self, url: &str, source: &str, kind: &str, method: &str) -> String {
        let method = if method.is_empty() { "GET" } else { method };
        let req = match Request::new(url, source, if kind.is_empty() { "other" } else { kind }, method) {
            Ok(r) => r,
            Err(_) => return "{}".to_string(),
        };
        let r = self.engine.check_network_request(&req);
        let mut out = String::from("{");
        let mut add = |k: &str, v: String| {
            if out.len() > 1 { out.push(','); }
            out.push_str(&q(k));
            out.push(':');
            out.push_str(&v);
        };
        if r.filter.is_some() { add("m", "true".into()); }
        if r.should_block() { add("b", "true".into()); }
        if r.important { add("i", "true".into()); }
        if r.exception.is_some() { add("x", "true".into()); }
        if let Some(d) = &r.redirect {
            if let Some(name) = self.redirects.get(d) { add("r", q(name)); }
        }
        if let Some(u) = &r.rewritten_url {
            if u != url { add("u", q(u)); }
        }
        out.push('}');
        out
    }

    /// Element hiding for one document (top page or frame).
    pub fn cosmetic(&self, url: &str) -> String {
        let r = self.engine.url_cosmetic_resources(url);
        let mut hide: Vec<&String> = r.hide_selectors.iter().collect();
        hide.sort();
        hide.truncate(MAX_HIDE);
        let mut proc_: Vec<&String> = r.procedural_actions.iter().collect();
        proc_.sort();
        proc_.truncate(MAX_PROCEDURAL);
        let mut exc: Vec<&String> = r.exceptions.iter().collect();
        exc.sort();
        exc.truncate(MAX_EXCEPTIONS);
        // Exceptions stay as the engine wrote them: they come back unchanged in `hidden`.
        let list = |v: Vec<&String>| v.iter().map(|s| q(s)).collect::<Vec<_>>().join(",");
        let back = |v: Vec<&String>, json: bool| v.iter().map(|s| q(&restore(s, json))).collect::<Vec<_>>().join(",");
        format!(
            "{{\"hide\":[{}],\"proc\":[{}],\"exc\":[{}],\"generichide\":{}}}",
            back(hide, false), back(proc_, true), list(exc), r.generichide
        )
    }

    /// Generic rules for the classes and ids a document uses (after `cosmetic`, unless generichide).
    pub fn hidden(&self, classes: &[String], ids: &[String], exceptions: &[String]) -> String {
        let exc: HashSet<String> = exceptions.iter().take(MAX_EXCEPTIONS).cloned().collect();
        let c: Vec<&String> = classes.iter().take(MAX_CLASSES).collect();
        let i: Vec<&String> = ids.iter().take(MAX_CLASSES).collect();
        let sel = self.engine.hidden_class_id_selectors(c, i, &exc);
        format!("[{}]", sel.iter().take(MAX_HIDE).map(|s| q(s)).collect::<Vec<_>>().join(","))
    }
}

// ---------------- JNI (np.com.santoshkumaradhikari.browser.gecko.NepalShield) ----------------
mod jni_bridge {
    use super::Shield;
    use jni::objects::{JByteArray, JClass, JObjectArray, JString};
    use jni::sys::{jbyteArray, jlong, jstring};
    use jni::JNIEnv;
    use std::panic::{catch_unwind, AssertUnwindSafe};

    fn s(env: &mut JNIEnv, v: &JString) -> String {
        if v.is_null() { return String::new(); }
        env.get_string(v).map(|x| x.into()).unwrap_or_default()
    }
    fn strings(env: &mut JNIEnv, a: &JObjectArray) -> Vec<String> {
        let mut out = Vec::new();
        if a.is_null() { return out; }
        let n = env.get_array_length(a).unwrap_or(0);
        for i in 0..n {
            if let Ok(o) = env.get_object_array_element(a, i) {
                let js = JString::from(o);
                out.push(s(env, &js));
                let _ = env.delete_local_ref(js);
            }
        }
        out
    }
    fn out(env: &mut JNIEnv, v: String) -> jstring {
        env.new_string(v).map(|x| x.into_raw()).unwrap_or(std::ptr::null_mut())
    }
    unsafe fn shield<'a>(h: jlong) -> Option<&'a Shield> {
        if h == 0 { None } else { Some(&*(h as *const Shield)) }
    }

    /// ids[i] names the list in paths[i] (a UTF-8 file the app downloaded).
    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nBuild(
        mut env: JNIEnv, _c: JClass, ids: JObjectArray, paths: JObjectArray,
    ) -> jlong {
        let ids = strings(&mut env, &ids);
        let paths = strings(&mut env, &paths);
        catch_unwind(AssertUnwindSafe(|| {
            let mut lists = Vec::new();
            for (i, p) in paths.iter().enumerate() {
                if let Ok(bytes) = std::fs::read(p) {
                    lists.push((ids.get(i).cloned().unwrap_or_default(), String::from_utf8_lossy(&bytes).into_owned()));
                }
            }
            Box::into_raw(Box::new(Shield::build(&lists))) as jlong
        })).unwrap_or(0)
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nLoad(
        mut env: JNIEnv, _c: JClass, data: JByteArray, stats: JString,
    ) -> jlong {
        let bytes = env.convert_byte_array(&data).unwrap_or_default();
        let stats = s(&mut env, &stats);
        catch_unwind(AssertUnwindSafe(|| match Shield::load(&bytes, stats) {
            Some(x) => Box::into_raw(Box::new(x)) as jlong,
            None => 0,
        })).unwrap_or(0)
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nSave(
        env: JNIEnv, _c: JClass, h: jlong,
    ) -> jbyteArray {
        let data = match unsafe { shield(h) } {
            Some(x) => catch_unwind(AssertUnwindSafe(|| x.save())).unwrap_or_default(),
            None => Vec::new(),
        };
        env.byte_array_from_slice(&data).map(|x| x.into_raw()).unwrap_or(std::ptr::null_mut())
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nStats(
        mut env: JNIEnv, _c: JClass, h: jlong,
    ) -> jstring {
        let v = unsafe { shield(h) }.map(|x| x.stats.clone()).unwrap_or_else(|| "{}".into());
        out(&mut env, v)
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nCheck(
        mut env: JNIEnv, _c: JClass, h: jlong, url: JString, source: JString, kind: JString, method: JString,
    ) -> jstring {
        let (u, so, k, m) = (s(&mut env, &url), s(&mut env, &source), s(&mut env, &kind), s(&mut env, &method));
        let v = match unsafe { shield(h) } {
            Some(x) => catch_unwind(AssertUnwindSafe(|| x.check(&u, &so, &k, &m))).unwrap_or_else(|_| "{}".into()),
            None => "{}".into(),
        };
        out(&mut env, v)
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nCosmetic(
        mut env: JNIEnv, _c: JClass, h: jlong, url: JString,
    ) -> jstring {
        let u = s(&mut env, &url);
        let v = match unsafe { shield(h) } {
            Some(x) => catch_unwind(AssertUnwindSafe(|| x.cosmetic(&u))).unwrap_or_else(|_| "{}".into()),
            None => "{}".into(),
        };
        out(&mut env, v)
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nHidden(
        mut env: JNIEnv, _c: JClass, h: jlong, classes: JObjectArray, ids: JObjectArray, exceptions: JObjectArray,
    ) -> jstring {
        let (c, i, e) = (strings(&mut env, &classes), strings(&mut env, &ids), strings(&mut env, &exceptions));
        let v = match unsafe { shield(h) } {
            Some(x) => catch_unwind(AssertUnwindSafe(|| x.hidden(&c, &i, &e))).unwrap_or_else(|_| "[]".into()),
            None => "[]".into(),
        };
        out(&mut env, v)
    }

    #[no_mangle]
    pub extern "system" fn Java_np_com_santoshkumaradhikari_browser_gecko_NepalShield_nFree(
        _env: JNIEnv, _c: JClass, h: jlong,
    ) {
        if h != 0 { unsafe { drop(Box::from_raw(h as *mut Shield)); } }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn shield(rules: &str) -> Shield {
        Shield::build(&[("test".into(), rules.into())])
    }

    #[test]
    fn blocks_and_respects_exceptions() {
        let s = shield("||ads.example.com^\n@@||ads.example.com/allowed^\n");
        assert!(s.check("https://ads.example.com/x.js", "https://news.example.org/", "script", "GET").contains("\"b\":true"));
        let ok = s.check("https://ads.example.com/allowed/x.js", "https://news.example.org/", "script", "GET");
        assert!(ok.contains("\"x\":true") && !ok.contains("\"b\""));
    }

    #[test]
    fn important_beats_exception() {
        let s = shield("||t.example.com^$important\n@@||t.example.com^\n");
        let r = s.check("https://t.example.com/p.gif", "https://site.example.org/", "image", "GET");
        assert!(r.contains("\"b\":true") && r.contains("\"i\":true"));
    }

    #[test]
    fn request_type_matters() {
        let s = shield("||cdn.example.com^$script,third-party\n");
        assert!(s.check("https://cdn.example.com/a.js", "https://site.example.org/", "script", "GET").contains("\"b\""));
        assert!(!s.check("https://cdn.example.com/a.png", "https://site.example.org/", "image", "GET").contains("\"b\""));
        assert!(!s.check("https://cdn.example.com/a.js", "https://cdn.example.com/", "script", "GET").contains("\"b\""));
    }

    #[test]
    fn method_option() {
        let s = shield("||api.example.com/track$method=post\n");
        assert!(s.check("https://api.example.com/track", "https://site.example.org/", "xmlhttprequest", "POST").contains("\"b\""));
        assert!(!s.check("https://api.example.com/track", "https://site.example.org/", "xmlhttprequest", "GET").contains("\"b\""));
    }

    #[test]
    fn redirects_to_own_files() {
        let s = shield("||ads.example.com/ad.js$script,redirect=noop.js\n||px.example.com^$image,redirect=1x1.gif\n");
        assert!(s.check("https://ads.example.com/ad.js", "https://site.example.org/", "script", "GET").contains("\"r\":\"noop.js\""));
        assert!(s.check("https://px.example.com/p", "https://site.example.org/", "image", "GET").contains("\"r\":\"1x1.gif\""));
    }

    #[test]
    fn removeparam_rewrites() {
        let s = shield("$removeparam=utm_source\n");
        let r = s.check("https://shop.example.com/p?id=1&utm_source=x", "https://shop.example.com/", "xmlhttprequest", "GET");
        assert!(r.contains("\"u\":\"https://shop.example.com/p?id=1\""), "{}", r);
    }

    #[test]
    fn cosmetic_and_generic() {
        let s = shield("example.org##.sponsor\n##.ad-banner\nexample.org#@#.ad-banner\n");
        let c = s.cosmetic("https://www.example.org/");
        assert!(c.contains(".sponsor"), "{}", c);
        let g = s.hidden(&["ad-banner".into()], &[], &[]);
        assert!(g.contains(".ad-banner"));
        let v: serde_json::Value = serde_json::from_str(&c).unwrap();
        let exc: Vec<String> = v["exc"].as_array().unwrap().iter().map(|x| x.as_str().unwrap().to_string()).collect();
        assert!(!s.hidden(&["ad-banner".into()], &[], &exc).contains(".ad-banner"));
    }

    #[test]
    fn counts_unsupported_lines() {
        let s = shield("||ok.example.com^\n||bad.example.com^$unknownoption123\n! comment\n");
        assert!(s.stats.contains("\"network\":1") && s.stats.contains("\"unsupported\":1"), "{}", s.stats);
    }

    #[test]
    fn save_and_load_round_trip() {
        let s = shield("||ads.example.com^\n##.ad-box\n");
        let data = s.save();
        let t = Shield::load(&data, s.stats.clone()).unwrap();
        assert!(t.check("https://ads.example.com/x", "https://site.example.org/", "script", "GET").contains("\"b\""));
        assert!(Shield::load(&data[..data.len() / 2], String::new()).is_none());
    }
}

#[cfg(test)]
mod procedural_format {
    #[test]
    fn procedural_rules_are_structured() {
        let s = super::Shield::build(&[("t".into(), "example.org##div.post:has-text(Sponsored):upward(2)\nexample.org##.x:remove()\nexample.org##.y:style(opacity: 0 !important)\nexample.org##.z:remove-attr(onclick)\nexample.org##.w:has(> a.ad)\nexample.org##.k:matches-path(/news)\nexample.org##+js(set-constant, a, false)\n".into())]);
        let c = s.cosmetic("https://example.org/news");
        assert!(c.contains("has-text") && c.contains("\\\"remove\\\"") && c.contains("matches-path"), "{}", c);
        assert!(!c.contains("set-constant"), "scriptlets stay with the app's own runner: {}", c);
    }

    #[test]
    fn regular_expressions_survive() {
        let list = r#"example.org##a[href]:matches-attr(href="/__cft__\[0\]=[-\w]{290,}/"):upward(2)
example.org##:matches-path(/^\/(\?[a-z]+=\w+)?$/) .ad
example.org#?#div.post:has(> span:contains(/(Sponsored \d+|d'annonce|प्रायोजित)/)):not(:has(.ok))
example.org##.plain:has-text(Ad)
"#;
        let s = super::Shield::build(&[("t".into(), list.into())]);
        let c = s.cosmetic("https://example.org/");
        // Twice JSON for a procedural rule, once for a hiding rule.
        assert!(c.contains(r#"/__cft__\\\\[0\\\\]=[-\\\\w]{290,}/"#), "{}", c);
        assert!(c.contains(r#"/^\\\\/(\\\\?[a-z]+=\\\\w+)?$/"#), "{}", c);
        assert!(c.contains(r#"(Sponsored \\d+|d'annonce|प्रायोजित)"#), "{}", c);
        assert!(!c.contains('\u{E0F1}') && !c.contains('\u{E0F2}') && !c.contains('\u{E0F3}'), "{}", c);
        let again = super::Shield::load(&s.save(), String::new()).unwrap();
        assert_eq!(again.cosmetic("https://example.org/"), c);
    }
}
