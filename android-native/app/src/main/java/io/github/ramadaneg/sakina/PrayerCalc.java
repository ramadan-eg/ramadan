package io.github.ramadaneg.sakina;

import java.util.Calendar;
import java.util.TimeZone;

/** Prayer times by the Egyptian General Authority method (Fajr 19.5, Isha 17.5). */
final class PrayerCalc {
    static final String[] NAMES = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};

    private static double dsin(double d) { return Math.sin(Math.toRadians(d)); }
    private static double dcos(double d) { return Math.cos(Math.toRadians(d)); }
    private static double dtan(double d) { return Math.tan(Math.toRadians(d)); }
    private static double darcsin(double x) { return Math.toDegrees(Math.asin(x)); }
    private static double darccos(double x) { return Math.toDegrees(Math.acos(x)); }
    private static double darctan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    private static double darccot(double x) { return Math.toDegrees(Math.atan(1.0 / x)); }
    private static double fixAngle(double a) { a = a - 360.0 * Math.floor(a / 360.0); return a < 0 ? a + 360.0 : a; }
    private static double fixHour(double a) { a = a - 24.0 * Math.floor(a / 24.0); return a < 0 ? a + 24.0 : a; }

    /** Returns minutes after local midnight for each of the six events. */
    static int[] times(double lat, double lon, Calendar day, TimeZone tz) {
        int y = day.get(Calendar.YEAR), m = day.get(Calendar.MONTH) + 1, d = day.get(Calendar.DAY_OF_MONTH);
        if (m <= 2) { y -= 1; m += 12; }
        double a = Math.floor(y / 100.0), b = 2 - a + Math.floor(a / 4.0);
        double jd = Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
        double t = (jd - 2451545.0) / 36525.0;
        double gml = fixAngle(357.52911 + t * (35999.05029 - 0.0001537 * t));
        double gsl = fixAngle(280.46646 + t * (36000.76983 + 0.0003032 * t));
        double ee = 0.016708634 - t * (0.000042037 + 0.0000001267 * t);
        double gmlr = Math.toRadians(gml);
        double ctr = dsin(gml) * (1.914602 - t * (0.004817 + 0.000014 * t))
                + dsin(2 * gml) * (0.019993 - 0.000101 * t) + dsin(3 * gml) * 0.000289;
        double stl = gsl + ctr;
        double omega = 125.04 - 1934.136 * t;
        double appL = stl - 0.00569 - 0.00478 * dsin(omega);
        double e0 = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0;
        double ec = e0 + 0.00256 * dcos(omega);
        double decl = darcsin(dsin(ec) * dsin(appL));
        double yy = dtan(ec / 2.0); yy *= yy;
        double eot = 4.0 * Math.toDegrees(yy * dsin(2 * gsl) - 2 * ee * dsin(gml)
                + 4 * ee * yy * dsin(gml) * dcos(2 * gsl)
                - 0.5 * yy * yy * dsin(4 * gsl) - 1.25 * ee * ee * dsin(2 * gml));
        double tzHours = tz.getOffset(day.getTimeInMillis()) / 3600000.0;
        double dhuhr = fixHour(12.0 + tzHours - lon / 15.0 - eot / 60.0);

        double sunrise = dhuhr - hourAngle(lat, decl, 0.833);
        double maghrib = dhuhr + hourAngle(lat, decl, 0.833);
        double asr = dhuhr + hourAngle(lat, decl, -darccot(1.0 + dtan(Math.abs(lat - decl))));
        double fajr = dhuhr - hourAngle(lat, decl, 19.5);
        double isha = dhuhr + hourAngle(lat, decl, 17.5);

        return new int[]{toMin(fajr), toMin(sunrise), toMin(dhuhr), toMin(asr), toMin(maghrib), toMin(isha)};
    }

    private static double hourAngle(double lat, double decl, double angle) {
        double cosHa = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat));
        if (cosHa > 1) cosHa = 1;
        if (cosHa < -1) cosHa = -1;
        return darccos(cosHa) / 15.0;
    }

    private static int toMin(double hours) {
        hours = fixHour(hours);
        return (int) Math.round(hours * 60.0);
    }
}
