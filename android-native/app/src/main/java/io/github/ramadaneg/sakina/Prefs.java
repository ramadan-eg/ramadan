package io.github.ramadaneg.sakina;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("sakina", Context.MODE_PRIVATE); }
    static double getLat(Context c) { return Double.longBitsToDouble(p(c).getLong("lat", Double.doubleToLongBits(30.5877))); }
    static double getLon(Context c) { return Double.longBitsToDouble(p(c).getLong("lon", Double.doubleToLongBits(31.5020))); }
    static int getLead(Context c) { return p(c).getInt("lead", 20); }
    static void set(Context c, double lat, double lon, int lead) {
        p(c).edit().putLong("lat", Double.doubleToLongBits(lat))
                .putLong("lon", Double.doubleToLongBits(lon)).putInt("lead", lead).apply();
        Alerts.scheduleAll(c);
        Widgets.refreshAll(c);
    }
    static boolean alertsOn(Context c) { return p(c).getBoolean("alerts", true); }
    static void setAlerts(Context c, boolean on) { p(c).edit().putBoolean("alerts", on).apply(); }
    static long reliabilityAskedAt(Context c) { return p(c).getLong("rel_ask", 0L); }
    static void setReliabilityAskedAt(Context c, long ms) { p(c).edit().putLong("rel_ask", ms).apply(); }
}
