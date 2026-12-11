package io.github.ramadaneg.sakina;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String BASE = "https://ramadan-eg.github.io/ramadan/";
    private WebView web;
    private static final Map<String, String> MIME = new HashMap<>();
    static {
        MIME.put("html", "text/html; charset=utf-8");
        MIME.put("js", "application/javascript; charset=utf-8");
        MIME.put("css", "text/css; charset=utf-8");
        MIME.put("json", "application/json; charset=utf-8");
        MIME.put("webmanifest", "application/manifest+json; charset=utf-8");
        MIME.put("png", "image/png");
        MIME.put("svg", "image/svg+xml");
        MIME.put("woff2", "font/woff2");
        MIME.put("woff", "font/woff");
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(0xFF07110D);
        w.setNavigationBarColor(0xFF07110D);
        Alerts.ensureChannel(this);
        askNotificationPermission();

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        web.setBackgroundColor(0xFF07110D);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                String url = req.getUrl().toString();
                if (!url.startsWith(BASE)) return null;
                String path = url.substring(BASE.length());
                int q = path.indexOf('?');
                if (q >= 0) path = path.substring(0, q);
                int h = path.indexOf('#');
                if (h >= 0) path = path.substring(0, h);
                if (path.isEmpty()) path = "index.html";
                String ext = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1).toLowerCase() : "html";
                try {
                    InputStream in = getAssets().open("www/" + path);
                    String mime = MIME.containsKey(ext) ? MIME.get(ext) : "application/octet-stream";
                    return new WebResourceResponse(mime, "utf-8", in);
                } catch (IOException e) {
                    return null;
                }
            }

            @Override public void onPageFinished(WebView v, String url) {
                if (!url.startsWith(BASE)) return;
                Alerts.scheduleAll(MainActivity.this);
                v.evaluateJavascript("(function(){try{var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);if(k.indexOf('rmd.')===0)o[k]=localStorage.getItem(k);}return JSON.stringify(o);}catch(e){return '{}';}})()",
                        MainActivity.this::readSettings);
            }
        });
        setContentView(web);
        web.loadUrl(BASE + "index.html");
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void openReliability() {
                runOnUiThread(() -> Reliability.show(MainActivity.this));
            }
        }, "Sakina");
        UpdateChecker.checkQuietly(this);
    }

    private void readSettings(String json) {
        if (json == null || json.length() < 3) return;
        String unescaped = json.replace("\\\"", "\"").replace("\\\\", "\\");
        double lat = 30.5877, lon = 31.5020;
        int lead = 20;
        try {
            JSONObject o = new JSONObject(unescaped);
            Iterator<String> keys = o.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                String raw = o.optString(key, "");
                String lk = key.toLowerCase();
                double num = parse(raw);
                if (Double.isNaN(num)) continue;
                if (lk.contains("lat")) lat = num;
                else if (lk.contains("lon") || lk.contains("lng")) lon = num;
                else if (lk.contains("lead") || lk.contains("before") || lk.contains("alert")) {
                    if (num > 0 && num < 120) lead = (int) num;
                }
            }
        } catch (Exception ignored) {
        }
        Prefs.set(this, lat, lon, lead);
        Alerts.scheduleAll(this);
    }

    private static double parse(String s) {
        try {
            StringBuilder b = new StringBuilder();
            for (char c : s.toCharArray()) {
                if ((c >= '0' && c <= '9') || c == '.' || c == '-') b.append(c);
                else if (b.length() > 0) break;
            }
            return b.length() == 0 ? Double.NaN : Double.parseDouble(b.toString());
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onResume() {
        super.onResume();
        Alerts.scheduleAll(this);
        Reliability.maybeShow(this);
    }
}
