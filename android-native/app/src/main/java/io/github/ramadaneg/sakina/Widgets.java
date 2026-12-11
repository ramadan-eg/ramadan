package io.github.ramadaneg.sakina;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.util.Calendar;
import java.util.TimeZone;

/** Builds and pushes the home-screen widgets: gold ring, countdown, five prayer times. */
final class Widgets {
    /** fajr, dhuhr, asr, maghrib, isha - sunrise is not a prayer. */
    private static final int[] PRAYERS = {0, 2, 3, 4, 5};
    private static final int[] NAME_IDS = {R.id.w_n0, R.id.w_n1, R.id.w_n2, R.id.w_n3, R.id.w_n4};
    private static final int[] TIME_IDS = {R.id.w_t0, R.id.w_t1, R.id.w_t2, R.id.w_t3, R.id.w_t4};

    static final int MODE_COMPACT = 0;
    static final int MODE_LARGE = 1;
    static final int MODE_WIDE = 2;

    static final String TICK = "sakina.widget.tick";
    private static final int TICK_REQUEST = 9001;

    private Widgets() {}

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        boolean any = false;
        any |= push(c, m, WidgetCompactFanoos.class, R.layout.widget_compact_fanoos, true, MODE_COMPACT);
        any |= push(c, m, WidgetCompactCream.class, R.layout.widget_compact_cream, false, MODE_COMPACT);
        any |= push(c, m, WidgetLargeFanoos.class, R.layout.widget_large_fanoos, true, MODE_LARGE);
        any |= push(c, m, WidgetLargeCream.class, R.layout.widget_large_cream, false, MODE_LARGE);
        any |= push(c, m, WidgetWideFanoos.class, R.layout.widget_wide_fanoos, true, MODE_WIDE);
        any |= push(c, m, WidgetWideCream.class, R.layout.widget_wide_cream, false, MODE_WIDE);
        syncTick(c, any);
    }

    private static boolean push(Context c, AppWidgetManager m, Class<?> cls, int layout, boolean dark, int mode) {
        int[] ids = m.getAppWidgetIds(new ComponentName(c, cls));
        if (ids == null || ids.length == 0) return false;
        RemoteViews rv = build(c, layout, dark, mode);
        for (int id : ids) m.updateAppWidget(id, rv);
        return true;
    }

    /** One heartbeat a minute so the ring and the words move by themselves; only while a widget exists. */
    private static void syncTick(Context c, boolean widgetsPresent) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, AlarmReceiver.class).setAction(TICK);
        PendingIntent pi = PendingIntent.getBroadcast(c, TICK_REQUEST, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!widgetsPresent) {
            am.cancel(pi);
            return;
        }
        long now = System.currentTimeMillis();
        long next = now - (now % 60_000L) + 60_000L;
        am.setRepeating(AlarmManager.RTC, next, 60_000L, pi);
    }

    static RemoteViews build(Context c, int layout, boolean dark, int mode) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);
        TimeZone tz = TimeZone.getDefault();
        double lat = Prefs.getLat(c), lon = Prefs.getLon(c);
        long now = System.currentTimeMillis();

        Calendar today = Calendar.getInstance(tz);
        int[] t = PrayerCalc.times(lat, lon, today, tz);

        int nextIdx = -1;
        long nextAt = 0;
        int nextMins = 0;
        for (int p : PRAYERS) {
            long at = at(today, t[p], tz);
            if (at > now) {
                nextIdx = p;
                nextAt = at;
                nextMins = t[p];
                break;
            }
        }
        if (nextIdx < 0) {
            Calendar tm = Calendar.getInstance(tz);
            tm.add(Calendar.DAY_OF_YEAR, 1);
            int[] t2 = PrayerCalc.times(lat, lon, tm, tz);
            nextIdx = 0;
            nextMins = t2[0];
            nextAt = at(tm, t2[0], tz);
        }

        long prevAt = previousPrayer(today, t, tz, now);
        int pct = 0;
        long span = nextAt - prevAt;
        if (span > 0) pct = (int) Math.max(0, Math.min(100, (now - prevAt) * 100 / span));

        int gold = dark ? 0xFFE8C489 : 0xFF8A5A22;
        int ink = dark ? 0xFFF3EAD6 : 0xFF22332B;
        int mute = dark ? 0xFF9C8F7C : 0xFF6B7A71;
        int amber = dark ? 0xFFFFB35C : 0xFFA4702C;

        if (mode == MODE_LARGE) {
            rv.setProgressBar(R.id.w_bar, 100, pct, false);
            for (int i = 0; i < PRAYERS.length; i++) {
                int p = PRAYERS[i];
                boolean isNext = p == nextIdx;
                rv.setTextViewText(NAME_IDS[i], PrayerCalc.NAMES[p]);
                rv.setTextViewText(TIME_IDS[i], hhmm(t[p]));
                rv.setTextColor(NAME_IDS[i], isNext ? gold : mute);
                rv.setTextColor(TIME_IDS[i], isNext ? gold : ink);
            }
            long maghrib = at(today, t[4], tz);
            long target;
            String label;
            if (now < maghrib) {
                target = maghrib;
                label = "الإفطار بعد";
            } else {
                Calendar tm = Calendar.getInstance(tz);
                tm.add(Calendar.DAY_OF_YEAR, 1);
                int[] t2 = PrayerCalc.times(lat, lon, tm, tz);
                target = at(tm, t2[0], tz);
                label = "السحور بعد";
            }
            rv.setTextViewText(R.id.w_cd_label, label);
            rv.setTextColor(R.id.w_cd_label, mute);
            rv.setTextColor(R.id.w_cd, amber);
            countdown(rv, R.id.w_cd, target - now, false, true);
        } else if (mode == MODE_WIDE) {
            rv.setProgressBar(R.id.w_bar, 100, pct, false);
            rv.setTextViewText(R.id.w_name, PrayerCalc.NAMES[nextIdx]);
            rv.setTextViewText(R.id.w_time, hhmm(nextMins));
            rv.setTextColor(R.id.w_name, gold);
            rv.setTextColor(R.id.w_time, ink);
            rv.setTextColor(R.id.w_cd, amber);
            countdown(rv, R.id.w_cd, nextAt - now, false, true);
        } else {
            rv.setProgressBar(R.id.w_ring, 100, pct, false);
            rv.setTextViewText(R.id.w_name, PrayerCalc.NAMES[nextIdx]);
            rv.setTextViewText(R.id.w_time, hhmm(nextMins));
            rv.setTextColor(R.id.w_name, gold);
            rv.setTextColor(R.id.w_time, mute);
            rv.setTextColor(R.id.w_cd, amber);
            countdown(rv, R.id.w_cd, nextAt - now, false, false);
        }

        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.w_root, pi);
        return rv;
    }

    /**
     * Hours and minutes normally, a ticking seconds countdown only in the last minute.
     * prefix adds "فاضل"; fullWords=false uses the short form that fits the 2x2 ring.
     */
    private static void countdown(RemoteViews rv, int id, long ms, boolean prefix, boolean fullWords) {
        if (ms < 0) ms = 0;
        if (ms <= 60_000L) {
            rv.setChronometer(id, SystemClock.elapsedRealtime() + ms, "%s", true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) rv.setChronometerCountDown(id, true);
            return;
        }
        long minutes = Math.max(1, Math.round(ms / 60_000.0));
        rv.setChronometer(id, SystemClock.elapsedRealtime(), "%s", false);
        String text = fullWords ? human(minutes) : shortForm(minutes);
        rv.setTextViewText(id, prefix ? "فاضل " + text : text);
    }

    /** "ساعتين و٣٥ دقيقة" / "٤٥ دقيقة" / "ساعة" - Arabic-Indic digits like the rest of the app. */
    private static String human(long minutes) {
        long h = minutes / 60;
        long m = minutes % 60;
        StringBuilder b = new StringBuilder();
        if (h > 0) b.append(hours(h));
        if (m > 0) {
            if (b.length() > 0) b.append(" و");
            b.append(minutesWord(m));
        }
        return b.toString();
    }

    private static String hours(long h) {
        if (h == 1) return "ساعة";
        if (h == 2) return "ساعتين";
        if (h >= 3 && h <= 10) return arDigits(String.valueOf(h)) + " ساعات";
        return arDigits(String.valueOf(h)) + " ساعة";
    }

    private static String minutesWord(long m) {
        if (m == 1) return "دقيقة";
        if (m == 2) return "دقيقتين";
        if (m >= 3 && m <= 10) return arDigits(String.valueOf(m)) + " دقائق";
        return arDigits(String.valueOf(m)) + " دقيقة";
    }

    /** Compact form for the 2x2 ring, where the full phrase would not fit. */
    private static String shortForm(long minutes) {
        long h = minutes / 60;
        long m = minutes % 60;
        if (h == 0) return minutesWord(m);
        if (m == 0) return arDigits(String.valueOf(h)) + "س";
        return arDigits(String.valueOf(h)) + "س " + arDigits(String.valueOf(m)) + "د";
    }

    private static long previousPrayer(Calendar today, int[] t, TimeZone tz, long now) {
        long prev = startOfDay(today, tz);
        for (int p : PRAYERS) {
            long at = at(today, t[p], tz);
            if (at <= now) prev = at;
            else break;
        }
        return prev;
    }

    private static long startOfDay(Calendar ref, TimeZone tz) {
        Calendar d = Calendar.getInstance(tz);
        d.clear();
        d.set(ref.get(Calendar.YEAR), ref.get(Calendar.MONTH), ref.get(Calendar.DAY_OF_MONTH));
        return d.getTimeInMillis();
    }

    private static long at(Calendar day, int minutes, TimeZone tz) {
        Calendar d = Calendar.getInstance(tz);
        d.clear();
        d.set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH),
                minutes / 60, minutes % 60, 0);
        return d.getTimeInMillis();
    }

    private static final char[] AR_DIGITS = {'\u0660', '\u0661', '\u0662', '\u0663', '\u0664',
            '\u0665', '\u0666', '\u0667', '\u0668', '\u0669'};

    /** The app writes numbers in Arabic-Indic digits; the widget matches it. */
    private static String arDigits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            b.append(ch >= '0' && ch <= '9' ? AR_DIGITS[ch - '0'] : ch);
        }
        return b.toString();
    }

    private static String hhmm(int minutes) {
        return arDigits(String.format("%02d:%02d", minutes / 60, minutes % 60));
    }
}
