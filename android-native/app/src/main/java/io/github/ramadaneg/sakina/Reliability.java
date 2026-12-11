package io.github.ramadaneg.sakina;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

/**
 * Android 12+ asks the user for two separate permissions before an alert can be trusted
 * with the app closed: exact alarms, and battery-optimisation exemption. Xiaomi, Samsung
 * and Oppo kill inexact alarms silently, so this screen asks for both in plain Arabic.
 */
final class Reliability {
    private static final long REPEAT_MS = 72L * 3600_000L;

    static boolean exactOk(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    static boolean batteryOk(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    static boolean allOk(Context c) { return exactOk(c) && batteryOk(c); }

    /** Shows the explanation on first run, then again (at most every 3 days) while it is still needed. */
    static void maybeShow(Activity a) {
        if (a == null || a.isFinishing()) return;
        if (allOk(a)) return;
        long last = Prefs.reliabilityAskedAt(a);
        long now = System.currentTimeMillis();
        if (last != 0 && now - last < REPEAT_MS) return;
        Prefs.setReliabilityAskedAt(a, now);
        show(a);
    }

    static void show(final Activity a) {
        if (a == null || a.isFinishing()) return;
        boolean exact = exactOk(a), battery = batteryOk(a);
        String msg;
        if (!exact && !battery) {
            msg = "عشان تنبيه الأذان يرن في معاده والتطبيق مقفول، أندرويد محتاج منك حاجتين:\n\n"
                    + "١. تسمح للتطبيق بالمنبهات الدقيقة (Alarms & reminders).\n"
                    + "٢. تستثنيه من توفير البطارية، لأن شاومي وسامسونج بيقفلوا التنبيهات من غير ما يقولوا.\n\n"
                    + "دي حاجات النظام نفسه بيسأل عليها، مش إعلانات. لو ما عملتهاش التنبيه ممكن يتأخر أو ميرنش.";
        } else if (!exact) {
            msg = "فاضل إذن واحد: المنبهات الدقيقة (Alarms & reminders).\n\n"
                    + "من غيره أندرويد ممكن يأخر تنبيه الأذان دقايق. من الإعدادات: التطبيقات ← سكينة ← المنبهات والتذكيرات ← اسمح.";
        } else {
            msg = "فاضل حاجة واحدة: استثناء التطبيق من توفير البطارية.\n\n"
                    + "شاومي وسامسونج وأوبو بيقفلوا التنبيهات لما الموبايل ينام. من الإعدادات: البطارية ← توفير البطارية ← سكينة ← بدون قيود.";
        }
        new AlertDialog.Builder(a)
                .setTitle("خلّي التنبيه ميضيعش")
                .setMessage(msg)
                .setPositiveButton("افتح الإعدادات", (d, w) -> openNext(a))
                .setNegativeButton("بعدين", null)
                .setCancelable(true)
                .show();
    }

    private static void openNext(Activity a) {
        try {
            if (!exactOk(a) && Build.VERSION.SDK_INT >= 31) {
                a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + a.getPackageName())));
                return;
            }
            if (!batteryOk(a)) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + a.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                a.startActivity(i);
                return;
            }
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                a.startActivity(i);
            } catch (Exception ignored) {
            }
        }
    }

    static void toast(Activity a, String msg) {
        try {
            Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
        } catch (Exception ignored) {
        }
    }
}
