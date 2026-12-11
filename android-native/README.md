# سكينة — تطبيق أندرويد أصلي

تطبيق WebView بيحمّل صفحات الموقع من جوه التطبيق (assets/www) بدل الشبكة، فبيفتح من الأيقونة على طول، من غير شريط متصفح، وشغال أوفلاين.

- `app/src/main/java/.../MainActivity.java` — الـWebView وتحميل الأصول المحلية
- `PrayerCalc.java` — حساب المواقيت (طريقة الهيئة المصرية العامة للمساحة: الفجر ١٩.٥، العشاء ١٧.٥)
- `Alerts.java` + `AlarmReceiver.java` + `BootReceiver.java` — تنبيه قبل الأذان بـAlarmManager، شغال والتطبيق مقفول
- `Widgets.java` + `Widget*` — أربع ويدجت للشاشة الرئيسية (دائرة/مواقيت × فانوس/نهاري)
- `UpdateChecker.java` — يقرأ `version.json` من الموقع ويقترح التحديث

## بناء

محتاج JDK 17 وAndroid SDK (compileSdk 36).

```bash
# الأصول: انسخ ملفات الموقع من جذر المستودع
mkdir -p app/src/main/assets/www
cp ../index.html ../engine.js ../sw.js ../manifest.webmanifest ../icon-192.png ../icon-512.png ../icon.svg app/src/main/assets/www/
cp -r ../fonts app/src/main/assets/www/

./gradlew assembleRelease
```

التوقيع بمفتاح `sakina` (نفس المفتاح في كل الإصدارات عشان التحديث يتركب فوق القديم من غير ما يمسح البيانات).
