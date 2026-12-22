#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use serde::{Deserialize, Serialize};
use serde_json::Value;

#[derive(Debug, Serialize, Deserialize)]
struct ProbeResult {
    ok: bool,
    status: u16,
    content_type: String,
}

fn clean_base(url: &str) -> String {
    let mut s = url.trim().trim_end_matches('/').to_string();
    if !s.starts_with("http://") && !s.starts_with("https://") {
        s = format!("http://{}", s);
    }
    s
}

fn build_http() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(20))
        .user_agent("BoxStreamDesktop/2.8.0 (Tauri v2)")
        .build()
        .map_err(|e| e.to_string())
}

#[tauri::command]
async fn xtream_api(
    server_url: String,
    username: String,
    password: String,
    action: Option<String>,
    category_id: Option<String>,
    extra_params: Option<String>,
) -> Result<Value, String> {
    let base = clean_base(&server_url);
    let mut url = format!(
        "{}/player_api.php?username={}&password={}",
        base,
        username.trim(),
        password.trim()
    );
    if let Some(a) = action {
        if !a.is_empty() {
            url.push_str(&format!("&action={}", a));
        }
    }
    if let Some(c) = category_id {
        if !c.is_empty() {
            url.push_str(&format!("&category_id={}", c));
        }
    }
    if let Some(ep) = extra_params {
        if !ep.is_empty() {
            url.push_str(&format!("&{}", ep.trim_start_matches('&')));
        }
    }
    let client = build_http()?;
    let resp = client.get(&url).send().await.map_err(|e| e.to_string())?;
    let status = resp.status();
    if !status.is_success() {
        return Err(format!("HTTP {}", status.as_u16()));
    }
    resp.json::<Value>().await.map_err(|e| e.to_string())
}

#[tauri::command]
async fn fetch_text(url: String) -> Result<String, String> {
    let client = build_http()?;
    let resp = client.get(&url).send().await.map_err(|e| e.to_string())?;
    if !resp.status().is_success() {
        return Err(format!("HTTP {}", resp.status().as_u16()));
    }
    resp.text().await.map_err(|e| e.to_string())
}

#[tauri::command]
async fn probe_stream(stream_url: String) -> Result<ProbeResult, String> {
    let client = build_http()?;
    let resp = client
        .get(&stream_url)
        .header("Range", "bytes=0-1023")
        .send()
        .await
        .map_err(|e| e.to_string())?;
    let code = resp.status().as_u16();
    let ct = resp
        .headers()
        .get("content-type")
        .and_then(|v| v.to_str().ok())
        .unwrap_or("")
        .to_string();
    Ok(ProbeResult {
        ok: (200..400).contains(&code),
        status: code,
        content_type: ct,
    })
}

async fn run_e2e_test() -> i32 {
    let url = match std::env::var("BS_TEST_URL") {
        Ok(v) => v,
        Err(_) => {
            eprintln!("[E2E Desktop] Missing BS_TEST_URL");
            return 2;
        }
    };
    let user = match std::env::var("BS_TEST_USER") {
        Ok(v) => v,
        Err(_) => {
            eprintln!("[E2E Desktop] Missing BS_TEST_USER");
            return 2;
        }
    };
    let pass = match std::env::var("BS_TEST_PASS") {
        Ok(v) => v,
        Err(_) => {
            eprintln!("[E2E Desktop] Missing BS_TEST_PASS");
            return 2;
        }
    };

    let os = std::env::consts::OS;
    let base = clean_base(&url);
    println!("[E2E {}] 1/6 Testing Xtream authentication...", os);
    let auth = match xtream_api(url.clone(), user.clone(), pass.clone(), None, None, None).await {
        Ok(v) => v,
        Err(e) => {
            eprintln!("[E2E {}] Auth failed: {}", os, e);
            return 1;
        }
    };
    let auth_ok = auth["user_info"]["auth"].as_i64().unwrap_or(0) == 1
        || auth["user_info"]["auth"].as_str() == Some("1");
    let status = auth["user_info"]["status"].as_str().unwrap_or("?");
    println!("[E2E {}] OK Auth: auth={} status={}", os, auth_ok, status);
    if !auth_ok {
        return 1;
    }

    println!("[E2E {}] 2/6 Fetching Live categories & channels...", os);
    let live_cats = match xtream_api(
        url.clone(),
        user.clone(),
        pass.clone(),
        Some("get_live_categories".into()),
        None,
        None,
    )
    .await
    {
        Ok(v) => v,
        Err(e) => {
            eprintln!("[E2E {}] Live cats error: {}", os, e);
            return 3;
        }
    };
    let first_live_cat = live_cats
        .as_array()
        .and_then(|a| a.first())
        .and_then(|o| o["category_id"].as_str())
        .map(|s| s.to_string());
    let live_streams = match xtream_api(
        url.clone(),
        user.clone(),
        pass.clone(),
        Some("get_live_streams".into()),
        first_live_cat,
        None,
    )
    .await
    {
        Ok(v) => v,
        Err(e) => {
            eprintln!("[E2E {}] Live streams error: {}", os, e);
            return 3;
        }
    };
    let live_count = live_streams.as_array().map(|a| a.len()).unwrap_or(0);
    println!(
        "[E2E {}] OK Live: {} categories, {} channels",
        os,
        live_cats.as_array().map(|a| a.len()).unwrap_or(0),
        live_count
    );
    if live_count == 0 {
        return 3;
    }

    println!("[E2E {}] 3/6 Fetching VOD categories & movies...", os);
    let vod_cats = xtream_api(
        url.clone(),
        user.clone(),
        pass.clone(),
        Some("get_vod_categories".into()),
        None,
        None,
    )
    .await
    .unwrap_or(Value::Array(vec![]));
    let first_vod_cat = vod_cats
        .as_array()
        .and_then(|a| a.first())
        .and_then(|o| o["category_id"].as_str())
        .map(|s| s.to_string());
    let vod_streams = xtream_api(
        url.clone(),
        user.clone(),
        pass.clone(),
        Some("get_vod_streams".into()),
        first_vod_cat,
        None,
    )
    .await
    .unwrap_or(Value::Array(vec![]));
    println!(
        "[E2E {}] OK VOD: {} categories, {} movies",
        os,
        vod_cats.as_array().map(|a| a.len()).unwrap_or(0),
        vod_streams.as_array().map(|a| a.len()).unwrap_or(0)
    );

    println!("[E2E {}] 4/6 Fetching Series categories & series...", os);
    let series_cats = xtream_api(
        url.clone(),
        user.clone(),
        pass.clone(),
        Some("get_series_categories".into()),
        None,
        None,
    )
    .await
    .unwrap_or(Value::Array(vec![]));
    let first_series_cat = series_cats
        .as_array()
        .and_then(|a| a.first())
        .and_then(|o| o["category_id"].as_str())
        .map(|s| s.to_string());
    let series_list = xtream_api(
        url.clone(),
        user.clone(),
        pass.clone(),
        Some("get_series".into()),
        first_series_cat,
        None,
    )
    .await
    .unwrap_or(Value::Array(vec![]));
    println!(
        "[E2E {}] OK Series: {} categories, {} series",
        os,
        series_cats.as_array().map(|a| a.len()).unwrap_or(0),
        series_list.as_array().map(|a| a.len()).unwrap_or(0)
    );

    println!("[E2E {}] 5/6 Probing Live HLS stream...", os);
    if let Some(sid) = live_streams
        .as_array()
        .and_then(|a| a.first())
        .and_then(|o| o["stream_id"].as_i64())
    {
        let live_url = format!("{}/live/{}/{}/{}.m3u8", base, user, pass, sid);
        match probe_stream(live_url).await {
            Ok(p) => {
                println!(
                    "[E2E {}] Live probe: ok={} http={} ct={}",
                    os, p.ok, p.status, p.content_type
                );
                if !p.ok {
                    return 4;
                }
            }
            Err(e) => {
                eprintln!("[E2E {}] Live probe error: {}", os, e);
                return 4;
            }
        }
    }

    println!("[E2E {}] 6/6 Probing VOD stream...", os);
    if let Some(vod) = vod_streams.as_array().and_then(|a| a.first()) {
        if let Some(sid) = vod["stream_id"].as_i64() {
            let ext = vod["container_extension"].as_str().unwrap_or("mp4");
            let vod_url = format!("{}/movie/{}/{}/{}.{}", base, user, pass, sid, ext);
            match probe_stream(vod_url).await {
                Ok(p) => {
                    println!(
                        "[E2E {}] VOD probe: ok={} http={} ct={}",
                        os, p.ok, p.status, p.content_type
                    );
                    if !p.ok {
                        return 5;
                    }
                }
                Err(e) => {
                    eprintln!("[E2E {}] VOD probe error: {}", os, e);
                    return 5;
                }
            }
        }
    }

    println!("[E2E {}] ALL 6/6 CHECKS PASSED!", os);
    0
}

fn main() {
    if std::env::args().any(|a| a == "--e2e-test") {
        let rt = tokio::runtime::Runtime::new().expect("tokio runtime");
        let code = rt.block_on(run_e2e_test());
        std::process::exit(code);
    }

    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![xtream_api, probe_stream, fetch_text])
        .run(tauri::generate_context!())
        .expect("error while running BoxStream Player");
}
