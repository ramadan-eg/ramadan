package io.github.ramadaneg.sakina;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** Asks a small version file whether a newer APK exists, then hands it to the system installer. */
final class UpdateChecker {
    private static final String VERSION_URL = "https://ramadan-eg.github.io/ramadan/version.json";

    static void checkQuietly(Activity act) {
        Thread t = new Thread(() -> {
            try {
                JSONObject o = fetchJson();
                if (o == null) return;
                int remote = o.optInt("versionCode", 0);
                final int current = currentVersionCode(act);
                final String apkUrl = o.optString("apk", "");
                final String notes = o.optString("notes", "");
                if (remote <= current || apkUrl.isEmpty()) return;
                act.runOnUiThread(() -> prompt(act, notes, apkUrl));
            } catch (Throwable ignored) {
                // offline, no network, bad json: stay silent, never block the app
            }
        }, "update-check");
        t.setDaemon(true);
        t.start();
    }

    @SuppressWarnings("deprecation")
    private static int currentVersionCode(Activity act) {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private static JSONObject fetchJson() {
        HttpURLConnection c = null;
        try {
            URL u = new URL(VERSION_URL);
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(4000);
            c.setInstanceFollowRedirects(true);
            if (c.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
            }
            return new JSONObject(sb.toString());
        } catch (Throwable e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static void prompt(Activity act, String notes, String apkUrl) {
        if (act.isFinishing()) return;
        String body = notes.isEmpty() ? "فيه نسخة أحدث من التطبيق. التحديث بيحافظ على الختمة والعلامة والإعدادات." : notes;
        new AlertDialog.Builder(act)
                .setTitle("فيه تحديث جديد")
                .setMessage(body)
                .setPositiveButton("تحديث", (d, w) -> download(act, apkUrl))
                .setNegativeButton("بعدين", null)
                .show();
    }

    private static void download(Activity act, String apkUrl) {
        new Thread(() -> {
            File out = null;
            try {
                File dir = new File(act.getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();
                out = new File(dir, "sakina-update.apk");
                HttpURLConnection c = (HttpURLConnection) new URL(apkUrl).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(60000);
                c.setInstanceFollowRedirects(true);
                if (c.getResponseCode() != 200) throw new Exception("http " + c.getResponseCode());
                try (InputStream in = c.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
                c.disconnect();
                final File apk = out;
                act.runOnUiThread(() -> install(act, apk));
            } catch (Throwable e) {
                if (out != null) out.delete();
                act.runOnUiThread(() -> new AlertDialog.Builder(act)
                        .setTitle("التحديث مش نزل")
                        .setMessage("اتأكد من النت وجرب تاني بعدين.")
                        .setPositiveButton("تمام", null).show());
            }
        }, "update-download").start();
    }

    private static void install(Activity act, File apk) {
        try {
            Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Throwable e) {
            new AlertDialog.Builder(act).setTitle("التحديث مش نزل")
                    .setMessage("جرب تنزّله من اللينك.").setPositiveButton("تمام", null).show();
        }
    }
}
