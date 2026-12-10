/* Prayer time engine — Egyptian General Authority of Survey method.
 * Pure solar math (NOAA formulas). No network, no dependencies.
 * Fajr 19.5 deg, Isha 17.5 deg, Asr shadow factor 1 (jumhur), sunrise/sunset -0.833 deg.
 */
(function (global) {
  'use strict';
  var D2R = Math.PI / 180, R2D = 180 / Math.PI;

  function julianDay(y, m, d) {
    if (m <= 2) { y -= 1; m += 12; }
    var A = Math.floor(y / 100);
    var B = 2 - A + Math.floor(A / 4);
    return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + B - 1524.5;
  }

  function sunPosition(jd) {
    var T = (jd - 2451545.0) / 36525;
    var L0 = 280.46646 + T * (36000.76983 + T * 0.0003032);
    L0 = ((L0 % 360) + 360) % 360;
    var M = 357.52911 + T * (35999.05029 - 0.0001537 * T);
    var e = 0.016708634 - T * (0.000042037 + 0.0000001267 * T);
    var Mr = M * D2R;
    var C = Math.sin(Mr) * (1.914602 - T * (0.004817 + 0.000014 * T))
          + Math.sin(2 * Mr) * (0.019993 - 0.000101 * T)
          + Math.sin(3 * Mr) * 0.000289;
    var trueLong = L0 + C;
    var omega = 125.04 - 1934.136 * T;
    var lambda = trueLong - 0.00569 - 0.00478 * Math.sin(omega * D2R);
    var eps0 = 23 + (26 + (21.448 - T * (46.815 + T * (0.00059 - T * 0.001813))) / 60) / 60;
    var eps = eps0 + 0.00256 * Math.cos(omega * D2R);
    var decl = Math.asin(Math.sin(eps * D2R) * Math.sin(lambda * D2R)) * R2D;
    var yy = Math.tan(eps * D2R / 2);
    yy = yy * yy;
    var L0r = L0 * D2R;
    var eqTime = 4 * R2D * (yy * Math.sin(2 * L0r)
      - 2 * e * Math.sin(Mr)
      + 4 * e * yy * Math.sin(Mr) * Math.cos(2 * L0r)
      - 0.5 * yy * yy * Math.sin(4 * L0r)
      - 1.25 * e * e * Math.sin(2 * Mr));
    return { decl: decl, eqTime: eqTime };
  }

  function hourAngle(alt, lat, decl) {
    var cosH = (Math.sin(alt * D2R) - Math.sin(lat * D2R) * Math.sin(decl * D2R))
             / (Math.cos(lat * D2R) * Math.cos(decl * D2R));
    if (cosH > 1 || cosH < -1) return null;
    return Math.acos(cosH) * R2D;
  }

  /* Returns { fajr, sunrise, dhuhr, asr, maghrib, isha } as JS Date (UTC instants).
   * y/m/d are the local (Cairo) calendar date. */
  function compute(y, m, d, lat, lon, opts) {
    opts = opts || {};
    var fajrAngle = opts.fajrAngle != null ? opts.fajrAngle : 19.5;
    var ishaAngle = opts.ishaAngle != null ? opts.ishaAngle : 17.5;
    var horizon = opts.sunriseAltitude != null ? opts.sunriseAltitude : -0.833;
    var asrShadow = opts.asrShadow != null ? opts.asrShadow : 1;

    var jd0 = julianDay(y, m, d);
    var baseUTC = Date.UTC(y, m - 1, d);
    var s0 = sunPosition(jd0 + 0.5);

    function fromSun(decl, eqTime) {
      var noon = 720 - 4 * lon - eqTime;
      var hFajr = hourAngle(-fajrAngle, lat, decl);
      var hHor = hourAngle(horizon, lat, decl);
      var hIsha = hourAngle(-ishaAngle, lat, decl);
      var asrAlt = Math.atan(1 / (asrShadow + Math.tan(Math.abs(lat - decl) * D2R))) * R2D;
      var hAsr = hourAngle(asrAlt, lat, decl);
      return {
        fajr: hFajr == null ? null : noon - 4 * hFajr,
        sunrise: hHor == null ? null : noon - 4 * hHor,
        dhuhr: noon,
        asr: hAsr == null ? null : noon + 4 * hAsr,
        maghrib: hHor == null ? null : noon + 4 * hHor,
        isha: hIsha == null ? null : noon + 4 * hIsha
      };
    }

    var first = fromSun(s0.decl, s0.eqTime);
    var keys = ['fajr', 'sunrise', 'dhuhr', 'asr', 'maghrib', 'isha'];
    var out = {};
    for (var i = 0; i < keys.length; i++) {
      var k = keys[i];
      var mins = first[k];
      if (mins == null) { out[k] = null; continue; }
      for (var pass = 0; pass < 2; pass++) {
        var sE = sunPosition(jd0 + mins / 1440);
        var next = fromSun(sE.decl, sE.eqTime)[k];
        if (next == null) break;
        mins = next;
      }
      out[k] = new Date(baseUTC + Math.round(mins * 60000));
    }
    return out;
  }

  global.PrayerEngine = { compute: compute, julianDay: julianDay, sunPosition: sunPosition };
})(typeof window !== 'undefined' ? window : globalThis);
