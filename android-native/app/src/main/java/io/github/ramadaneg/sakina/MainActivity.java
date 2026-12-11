package io.github.ramadaneg.sakina;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.provider.OpenableColumns;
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
    private static final int REQ_ADHAN = 21;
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

            /** Opens the system file picker so the user can use his own adhan recording. */
            @JavascriptInterface public void pickAdhan() {
                runOnUiThread(MainActivity.this::pickAdhanFile);
            }

            @JavascriptInterface public void clearAdhan() {
                Prefs.setAdhan(MainActivity.this, null, null);
                Prefs.setAdhanVoice(MainActivity.this, AdhanPlayer.defaultVoice(MainActivity.this));
            }

            /** Which voice the real alert uses: "medina", "beautiful", "azan" or "device". */
            @JavascriptInterface public String adhanVoice() {
                return Prefs.adhanVoice(MainActivity.this);
            }

            @JavascriptInterface public void setAdhanVoice(String voice) {
                if (voice == null) return;
                if (!AdhanPlayer.DEVICE.equals(voice) && !AdhanPlayer.bundled(MainActivity.this).contains(voice)) return;
                Prefs.setAdhanVoice(MainActivity.this, voice);
                if (AdhanPlayer.DEVICE.equals(voice) && Prefs.adhanUri(MainActivity.this) == null) {
                    runOnUiThread(MainActivity.this::pickAdhanFile);   // needs a file first
                }
            }

            /** JSON: the bundled voices plus the device entry, whatever is actually bundled. */
            @JavascriptInterface public String adhanVoices() {
                return Voices.json(MainActivity.this);
            }

            /** Hears one bundled voice without saving it. */
            @JavascriptInterface public void previewVoice(String voice) {
                runOnUiThread(() -> {
                    if (!AdhanPlayer.preview(MainActivity.this, voice)) {
                        Reliability.toast(MainActivity.this, "مفيش صوت أذان مدمج في النسخة دي. اختار ملف من موبايلك.");
                    }
                });
            }

            @JavascriptInterface public void openCredits() {
                runOnUiThread(() -> Credits.show(MainActivity.this));
            }

            @JavascriptInterface public void previewAdhan() {
                runOnUiThread(() -> AdhanPlayer.play(MainActivity.this));
            }

            @JavascriptInterface public void stopAdhan() {
                runOnUiThread(AdhanPlayer::stop);
            }

            @JavascriptInterface public String adhanName() {
                String n = Prefs.adhanName(MainActivity.this);
                return n == null ? "" : n;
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

    /** System picker for an audio file. The grant is persisted so it survives a reboot. */
    private void pickAdhanFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("audio/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_ADHAN);
        } catch (Exception e) {
            Reliability.toast(this, "مش لاقي مشغّل ملفات على الموبايل. جرّب من مدير الملفات.");
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_ADHAN || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // Some providers do not offer a persistable grant; the file still plays until reboot.
        }
        String name = displayName(uri);
        Prefs.setAdhan(this, uri.toString(), name);
        Prefs.setAdhanVoice(this, AdhanPlayer.DEVICE);
        if (web != null) {
            web.evaluateJavascript("window.SakinaAdhanPicked && window.SakinaAdhanPicked(" + org.json.JSONObject.quote(name) + ")", null);
        }
        Reliability.toast(this, "تم. صوت الأذان بقى " + name);
        AdhanPlayer.play(this);
    }

    private String displayName(Uri uri) {
        Cursor cur = null;
        try {
            cur = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cur != null && cur.moveToFirst()) {
                String n = cur.getString(0);
                if (n != null && n.length() > 0) return n;
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) try {
                cur.close();
            } catch (Exception ignored) {
            }
        }
        String p = uri.getLastPathSegment();
        return p == null ? "ملف الأذان" : p;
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
