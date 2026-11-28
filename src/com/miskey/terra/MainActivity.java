package com.miskey.terra;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String HOST = "terra.local";
    private static final String START_URL = "https://" + HOST + "/";
    private static final long CACHE_LIMIT = 2L * 1024 * 1024 * 1024;
    private static final long LOG_LIMIT = 160L * 1024;

    /** 站点 URL 里的语言目录 -> APK 内置 story 目录 */
    private static final String[][] LANGS = {
            {"cn", "cn"}, {"tw", "tw"}, {"en", "en"}, {"jp", "jp"}, {"kr", "kr"},
            {"zh_CN", "cn"}, {"zh_TW", "tw"}, {"en_US", "en"}, {"ja_JP", "jp"}, {"ko_KR", "kr"}
    };

    private static final Map<String, String> MIME = new HashMap<String, String>();
    static {
        MIME.put("html", "text/html");
        MIME.put("js", "text/javascript");
        MIME.put("mjs", "text/javascript");
        MIME.put("css", "text/css");
        MIME.put("json", "application/json");
        MIME.put("txt", "text/plain");
        MIME.put("csv", "text/plain");
        MIME.put("png", "image/png");
        MIME.put("jpg", "image/jpeg");
        MIME.put("jpeg", "image/jpeg");
        MIME.put("webp", "image/webp");
        MIME.put("gif", "image/gif");
        MIME.put("svg", "image/svg+xml");
        MIME.put("ico", "image/x-icon");
        MIME.put("mp3", "audio/mpeg");
        MIME.put("ogg", "audio/ogg");
        MIME.put("m4a", "audio/mp4");
        MIME.put("wav", "audio/wav");
        MIME.put("woff", "font/woff");
        MIME.put("woff2", "font/woff2");
        MIME.put("ttf", "font/ttf");
        MIME.put("otf", "font/otf");
        MIME.put("wasm", "application/wasm");
        MIME.put("map", "application/json");
    }

    private WebView web;
    private File cacheDir;
    private File logFile;
    private View splash;
    private int rawCount;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cacheDir = new File(getFilesDir(), "httpcache");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        logFile = new File(getFilesDir(), "terralog.txt");
        log("--- app start v1.3 ---");
        trimCache();

        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int bg = night ? Color.parseColor("#121212") : Color.WHITE;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(bg);
        web = new WebView(this);
        web.setBackgroundColor(bg);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        TextView tv = new TextView(this);
        tv.setText("泰拉文库");
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(19);
        tv.setLetterSpacing(0.08f);
        tv.setTextColor(night ? Color.parseColor("#D8DEE6") : Color.parseColor("#3A4552"));
        tv.setBackgroundColor(bg);
        root.addView(tv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        splash = tv;

        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(bg);
            getWindow().setNavigationBarColor(bg);
            if (Build.VERSION.SDK_INT >= 23) {
                int flags = getWindow().getDecorView().getSystemUiVisibility();
                if (night) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                getWindow().getDecorView().setSystemUiVisibility(flags);
            }
        }

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setTextZoom(100);
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }
        s.setUserAgentString(s.getUserAgentString() + " TerraLibrary/1.3");

        web.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface
            public void log(String msg) {
                MainActivity.this.log("js: " + msg);
            }
        }, "TerraLog");

        web.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface
            public void set(final String color, final boolean dark) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        applyBars(color, dark);
                    }
                });
            }
        }, "TerraTheme");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                try {
                    Uri u = req.getUrl();
                    if (HOST.equals(u.getHost()) && "/api/prts".equals(u.getPath())) {
                        Map<String, String> h = new HashMap<String, String>();
                        h.put("Content-Type", "application/json");
                        h.put("Access-Control-Allow-Origin", "*");
                        return new WebResourceResponse("application/json", "utf-8", 200, "OK", h,
                                new java.io.ByteArrayInputStream(
                                        "{\"available\":false}".getBytes("UTF-8")));
                    }
                    if (HOST.equals(u.getHost())) {
                        String p = u.getPath();
                        WebResourceResponse rr = serveAsset(p);
                        if (rr != null) {
                            return rr;
                        }
                        return proxySite(p, u.getQuery(), req.getRequestHeaders());
                    }
                    if (u.getHost() != null && u.getHost().endsWith("cloudflareinsights.com")) {
                        return new WebResourceResponse("application/json", "utf-8", 204, "No Content",
                                new HashMap<String, String>(),
                                new java.io.ByteArrayInputStream(new byte[0]));
                    }
                    if (rawCount < 40 && "raw.githubusercontent.com".equals(u.getHost())) {
                        rawCount++;
                        log("raw-req " + u.toString());
                    }
                    WebResourceResponse local = serveStory(u);
                    if (local != null) {
                        return local;
                    }
                    if (isCacheable(req)) {
                        return cachedFetch(req, u);
                    }
                } catch (Throwable t) {
                    log("intercept failed: " + t);
                }
                return null;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (HOST.equals(u.getHost())) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception e) {
                    log("no handler for " + u);
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError e) {
                if (req == null || req.isForMainFrame()) {
                    log("net-error " + (req == null ? "?" : req.getUrl()) + " "
                            + (e == null ? "?" : e.getDescription()));
                }
            }

            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                String js = "(function(){"
                        + "if(window.__terraPatched)return;window.__terraPatched=1;"
                        + "function send(m){try{window.TerraLog&&window.TerraLog.log(m)}catch(e){}}"
                        + "window.addEventListener('error',function(e){send('error '+e.message+' @ '+(e.filename||'')+':'+e.lineno)});"
                        + "window.addEventListener('unhandledrejection',function(e){var r=e.reason;send('reject '+(r&&(r.stack||r.message)||r))});"
                        + "})();";
                v.evaluateJavascript(js, null);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                log("page-finished " + url);
                hideSplash();
                injectCustom();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                if (m == null) {
                    return true;
                }
                log("console-" + m.messageLevel() + " " + m.message()
                        + " @ " + m.sourceId() + ":" + m.lineNumber());
                return true;
            }
        });

        web.loadUrl(START_URL);
        web.postDelayed(new Runnable() {
            @Override
            public void run() {
                hideSplash();
            }
        }, 4000);
    }

    private void applyBars(String color, boolean dark) {
        int c = Color.WHITE;
        try {
            if (color != null && color.startsWith("rgb")) {
                String nums = color.substring(color.indexOf('(') + 1, color.indexOf(')'));
                String[] parts = nums.split(",");
                int r = (int) Float.parseFloat(parts[0].trim());
                int g = (int) Float.parseFloat(parts[1].trim());
                int b = (int) Float.parseFloat(parts[2].trim());
                c = Color.rgb(r, g, b);
            }
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(c);
            getWindow().setNavigationBarColor(c);
            if (Build.VERSION.SDK_INT >= 23) {
                int flags = getWindow().getDecorView().getSystemUiVisibility();
                if (dark) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                getWindow().getDecorView().setSystemUiVisibility(flags);
            }
        }
        if (web != null) {
            web.setBackgroundColor(c);
        }
    }

    private static String readAll(File f) {
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) {
                bo.write(buf, 0, r);
            }
            in.close();
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    private String readAssetText(String name) {
        try {
            InputStream in = getAssets().open(name);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) {
                bo.write(buf, 0, r);
            }
            in.close();
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    private void injectCustom() {
        try {
            String c = readAssetText("ui.css");
            String cf = readAll(new File(getFilesDir(), "ui.css"));
            if (cf.length() > 0) {
                c = cf;
            }
            {
                if (c.length() > 0) {
                    String js = "(function(){var id='terra-custom-style';var o=document.getElementById(id);"
                            + "if(o)o.remove();var s=document.createElement('style');s.id=id;"
                            + "s.textContent=" + org.json.JSONObject.quote(c) + ";document.head.appendChild(s);})();";
                    web.evaluateJavascript(js, null);
                    log("inject css " + c.length() + "B");
                }
            }
            String j = readAssetText("ui.js");
            String jf = readAll(new File(getFilesDir(), "ui.js"));
            if (jf.length() > 0) {
                j = jf;
            }
            {
                if (j.length() > 0) {
                    web.evaluateJavascript(j, null);
                    log("inject js " + j.length() + "B");
                }
            }
            File dump = new File(getFilesDir(), "dump_dom");
            if (dump.exists()) {
                String d = "(function(){"
                        + "function walk(el,d,out){if(d>7||out.length>260)return;"
                        + "var c=el.className&&typeof el.className==='string'?el.className:'';"
                        + "var t='';if(el.childNodes.length&&el.childNodes[0].nodeType===3)t=el.childNodes[0].nodeValue.trim().slice(0,18);"
                        + "out.push(d+' '+el.tagName+(c?'.'+c.trim().split(/\\s+/).join('.'):'')+(t?' >'+t:''));"
                        + "for(var i=0;i<el.children.length&&i<14;i++)walk(el.children[i],d+1,out);}"
                        + "var o=[];walk(document.body,0,o);"
                        + "try{window.TerraLog.log('DOMDUMP\\n'+o.join('\\n'))}catch(e){}"
                        + "})();";
                web.evaluateJavascript(d, null);
                log("dump requested");
            }
        } catch (Throwable t) {
            log("inject fail " + t);
        }
    }

    private void hideSplash() {
        final View sp = splash;
        if (sp == null) {
            return;
        }
        splash = null;
        sp.animate().alpha(0f).setDuration(260).withEndAction(new Runnable() {
            @Override
            public void run() {
                ViewGroup p = (ViewGroup) sp.getParent();
                if (p != null) {
                    p.removeView(sp);
                }
            }
        }).start();
    }

    /* ---------------- 内置站点资源 ---------------- */

    private WebResourceResponse serveAsset(String path) {
        String p = path == null ? "" : path;
        if (p.length() == 0 || p.endsWith("/")) {
            p = p + "index.html";
        }
        try {
            InputStream in = getAssets().open("web" + p);
            String mime = guessMime(p);
            WebResourceResponse r = new WebResourceResponse(mime, isText(mime) ? "utf-8" : null, in);
            Map<String, String> h = new HashMap<String, String>();
            h.put("Cache-Control", "public, max-age=31536000, immutable");
            h.put("Access-Control-Allow-Origin", "*");
            r.setResponseHeaders(h);
            return r;
        } catch (IOException e) {
            return null;
        }
    }

    /* ---------------- 在线回源（图片/音频/图文索引） ---------------- */

    private boolean online() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return true;
            }
            android.net.Network n = cm.getActiveNetwork();
            if (n == null) {
                return false;
            }
            android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(n);
            return caps != null && caps.hasCapability(
                    android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Throwable t) {
            return true;
        }
    }

    private static WebResourceResponse notFound(String what) {
        Map<String, String> h = new HashMap<String, String>();
        h.put("Content-Type", "text/plain");
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", h,
                new java.io.ByteArrayInputStream(new byte[0]));
    }

    private WebResourceResponse proxySite(String path, String query, Map<String, String> hdrs) {
        String mime = guessMime(path);
        String url = "https://terra-library.pages.dev" + path
                + (query == null || query.length() == 0 ? "" : "?" + query);
        String key = "site:" + path + (query == null ? "" : "?" + query);
        File f = new File(cacheDir, sha1(key));
        if (f.exists() && f.length() > 0) {
            try {
                return makeResp(mime, new FileInputStream(f));
            } catch (IOException ignored) {
            }
        }
        if (!online()) {
            log("offline-miss " + path);
            return notFound(path);
        }
        WebResourceResponse r = download(url, key, mime, hdrs);
        if (r == null) {
            log("proxy-fail " + path);
            return notFound(path);
        }
        return r;
    }

    private WebResourceResponse makeResp(String mime, InputStream in) {
        WebResourceResponse r = new WebResourceResponse(mime, isText(mime) ? "utf-8" : null, in);
        Map<String, String> h = new HashMap<String, String>();
        h.put("Access-Control-Allow-Origin", "*");
        r.setResponseHeaders(h);
        return r;
    }

    private WebResourceResponse download(String url, String key, String mime, Map<String, String> hdrs) {
        File f = new File(cacheDir, sha1(key));
        File tmp = new File(cacheDir, sha1(key) + "." + System.nanoTime() + ".tmp");
        HttpURLConnection c = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(25000);
            c.setInstanceFollowRedirects(true);
            if (hdrs != null && hdrs.get("Accept") != null) {
                c.setRequestProperty("Accept", hdrs.get("Accept"));
            }
            c.setRequestProperty("User-Agent", "TerraLibrary-Android/1.2");
            int code = c.getResponseCode();
            if (code != 200) {
                log("http " + code + " " + url);
                return null;
            }
            in = c.getInputStream();
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[65536];
            int r;
            long total = 0;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
                total += r;
            }
            out.close();
            out = null;
            in.close();
            in = null;
            if (total <= 0) {
                tmp.delete();
                return null;
            }
            if (f.exists()) {
                f.delete();
            }
            if (!tmp.renameTo(f)) {
                tmp.delete();
                return null;
            }
            return makeResp(mime, new FileInputStream(f));
        } catch (Throwable t) {
            log("dl-fail " + url + " :: " + t);
            tmp.delete();
            return null;
        } finally {
            try { if (out != null) out.close(); } catch (Exception ignored) { }
            try { if (in != null) in.close(); } catch (Exception ignored) { }
            if (c != null) c.disconnect();
        }
    }

    /* ---------------- 内置剧情（离线） ---------------- */

    private WebResourceResponse serveStory(Uri u) {
        String path = u.getPath();
        if (path == null || path.indexOf("/gamedata/story/") < 0) {
            return null;
        }
        String rel = null;
        for (String[] pair : LANGS) {
            String needle = "/" + pair[0] + "/gamedata/story/";
            int i = path.indexOf(needle);
            if (i >= 0) {
                rel = pair[1] + "/gamedata/story/" + path.substring(i + needle.length());
                break;
            }
        }
        if (rel == null) {
            return null;
        }
        rel = pctDecode(rel);
        if (rel.contains("..")) {
            return null;
        }
        try {
            InputStream in = getAssets().open("story/" + rel);
            String mime = guessMime(rel);
            WebResourceResponse r = new WebResourceResponse(mime, isText(mime) ? "utf-8" : null, in);
            Map<String, String> h = new HashMap<String, String>();
            h.put("Access-Control-Allow-Origin", "*");
            h.put("Cache-Control", "public, max-age=31536000, immutable");
            r.setResponseHeaders(h);
            return r;
        } catch (IOException e) {
            log("story-miss " + rel);
            return null;
        }
    }

    private static int hexVal(byte b) {
        if (b >= '0' && b <= '9') return b - '0';
        if (b >= 'a' && b <= 'f') return b - 'a' + 10;
        if (b >= 'A' && b <= 'F') return b - 'A' + 10;
        return -1;
    }

    private static String pctDecode(String s) {
        if (s.indexOf('%') < 0) {
            return s;
        }
        Charset cs = Charset.forName("UTF-8");
        byte[] b = s.getBytes(cs);
        ByteArrayOutputStream bo = new ByteArrayOutputStream(b.length);
        for (int i = 0; i < b.length; i++) {
            if (b[i] == '%' && i + 2 < b.length) {
                int hi = hexVal(b[i + 1]);
                int lo = hexVal(b[i + 2]);
                if (hi >= 0 && lo >= 0) {
                    bo.write((hi << 4) | lo);
                    i += 2;
                    continue;
                }
            }
            bo.write(b[i]);
        }
        return new String(bo.toByteArray(), cs);
    }

    /* ---------------- 网络缓存 ---------------- */

    private boolean isCacheable(WebResourceRequest req) {
        if (!"GET".equals(req.getMethod())) {
            return false;
        }
        Uri u = req.getUrl();
        if (!"raw.githubusercontent.com".equals(u.getHost())) {
            return false;
        }
        if (u.getQuery() != null) {
            return false;
        }
        String m = guessMime(u.getPath());
        return isText(m) || m.startsWith("image/") || m.startsWith("audio/");
    }

    private WebResourceResponse cachedFetch(WebResourceRequest req, Uri u) {
        Map<String, String> hdrs = req.getRequestHeaders();
        if (hdrs != null && hdrs.get("Range") != null) {
            return null;
        }
        String url = u.toString();
        String mime = guessMime(u.getPath());
        String key = "raw:" + url;
        File f = new File(cacheDir, sha1(key));
        if (f.exists() && f.length() > 0) {
            try {
                return makeResp(mime, new FileInputStream(f));
            } catch (IOException ignored) {
            }
        }
        if (!online()) {
            return null;
        }
        return download(url, key, mime, hdrs);
    }

    private void trimCache() {
        try {
            File[] fs = cacheDir.listFiles();
            if (fs == null) {
                return;
            }
            long total = 0;
            for (File f : fs) {
                total += f.length();
            }
            if (total > CACHE_LIMIT) {
                for (File f : fs) {
                    f.delete();
                }
                log("cache trimmed " + (total / 1048576) + "MB");
            }
        } catch (Throwable t) {
            log("trim fail " + t);
        }
    }

    /* ---------------- 工具 ---------------- */

    private static String guessMime(String path) {
        if (path == null) {
            return "application/octet-stream";
        }
        int i = path.lastIndexOf('.');
        if (i < 0 || i == path.length() - 1) {
            return "application/octet-stream";
        }
        String m = MIME.get(path.substring(i + 1).toLowerCase());
        return m == null ? "application/octet-stream" : m;
    }

    private static boolean isText(String mime) {
        return mime.startsWith("text/")
                || "application/json".equals(mime)
                || "application/wasm".equals(mime)
                || "image/svg+xml".equals(mime);
    }

    private static String sha1(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : d) {
                sb.append(String.format("%02x", x));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }

    private void log(String msg) {
        try {
            if (logFile.length() > LOG_LIMIT) {
                File old = new File(logFile.getParentFile(), "terralog.old.txt");
                if (old.exists()) {
                    old.delete();
                }
                logFile.renameTo(old);
            }
            FileOutputStream o = new FileOutputStream(logFile, true);
            o.write((String.valueOf(System.currentTimeMillis()) + " " + msg + "\n").getBytes("UTF-8"));
            o.close();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        if (web != null) {
            web.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
