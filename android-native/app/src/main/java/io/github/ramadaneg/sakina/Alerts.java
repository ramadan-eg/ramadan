package io.github.ramadaneg.sakina;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;
import java.util.TimeZone;

/** Schedules native prayer alerts with AlarmManager so they fire with the app closed. */
final class Alerts {
    static final String CHANNEL = "adhan";
    /** Silent channel: used when the bundled adhan recording plays, so no system tone plays under it. */
    static final String CHANNEL_ADHAN = "adhan_audio";
    private static final int DAYS = 7;

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "تنبيه الصلاة", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه قبل الأذان");
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_ADHAN) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ADHAN, "تنبيه الصلاة مع الأذان", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه قبل الأذان، الصوت بييجي من ملف الأذان جوه التطبيق");
            ch.setSound(null, null);
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
    }

    static void scheduleAll(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        ensureChannel(c);
        double lat = Prefs.getLat(c), lon = Prefs.getLon(c);
        int lead = Prefs.getLead(c);
        TimeZone tz = TimeZone.getDefault();
        long now = System.currentTimeMillis();
        for (int i = 0; i < DAYS; i++) {
            Calendar day = Calendar.getInstance(tz);
            day.add(Calendar.DAY_OF_YEAR, i);
            int[] mins = PrayerCalc.times(lat, lon, day, tz);
            for (int p = 0; p < mins.length; p++) {
                if (p == 1) continue; // sunrise is not a prayer
                Calendar at = Calendar.getInstance(tz);
                at.set(Calendar.HOUR_OF_DAY, mins[p] / 60);
                at.set(Calendar.MINUTE, mins[p] % 60);
                at.set(Calendar.SECOND, 0);
                at.set(Calendar.MILLISECOND, 0);
                long when = at.getTimeInMillis() - (long) lead * 60_000L;
                if (when <= now + 30_000L) continue;
                Intent i2 = new Intent(c, AlarmReceiver.class)
                        .putExtra("prayer", PrayerCalc.NAMES[p])
                        .putExtra("lead", lead)
                        .setAction("sakina.alarm." + i + "." + p);
                PendingIntent pi = PendingIntent.getBroadcast(c, i * 10 + p, i2,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                exact(am, when, pi);
                long prayerAt = when + (long) lead * 60_000L;
                Intent wi = new Intent(c, AlarmReceiver.class).setAction(Widgets.TICK + ".at");
                PendingIntent wpi = PendingIntent.getBroadcast(c, 2000 + i * 10 + p, wi,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                exact(am, prayerAt, wpi);
            }
        }
    }

    /**
     * Most reliable scheduling Android allows, in order: an alarm-clock alarm (survives Doze,
     * shows in the status bar), then an exact idle-proof alarm, then the inexact one as a last
     * resort so an alert is never silently dropped.
     */
    private static void exact(AlarmManager am, long when, PendingIntent pi) {
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, pi), pi);
            return;
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            return;
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
        try {
            am.set(AlarmManager.RTC_WAKEUP, when, pi);
        } catch (Exception ignored) {
        }
    }
}
