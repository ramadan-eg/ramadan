# سكينة — تطبيق أندرويد أصلي

تطبيق WebView بيحمّل صفحات الموقع من جوه التطبيق (assets/www) بدل الشبكة، فبيفتح من الأيقونة على طول، من غير شريط متصفح، وشغال أوفلاين.

- `MainActivity.java` — الـWebView وتحميل الأصول المحلية، وواجهة `window.Sakina` اللي الصفحة بتنادي عليها
- `PrayerCalc.java` — حساب المواقيت (طريقة الهيئة المصرية العامة للمساحة: الفجر ١٩.٥، العشاء ١٧.٥)
- `Alerts.java` + `AlarmReceiver.java` + `BootReceiver.java` — تنبيه قبل الأذان بمنبه دقيق (setAlarmClock، وبعده setExactAndAllowWhileIdle)، وبيتظبط تاني بعد التشغيل وتغيير الوقت أو المنطقة وتحديث التطبيق
- `Reliability.java` — شاشة عربي بتشرح إذن المنبهات الدقيقة واستثناء البطارية، وبتحوّل على إعدادات النظام على طول
- `AdhanPlayer.java` — مشغّل واحد للصوت كله. بيجرّب ملف المستخدم الأول، وبعده الأذان المدمج
- `Widgets.java` + `Widget*` — ستة ويدجت (دائرة ٢×٢، مواقيت ٤×٢، شريط ٤×١ — كل واحد فانوس ونهاري)
- `UpdateChecker.java` — يقرأ `version.json` من الموقع ويقترح التحديث

## اللي التطبيق بيقدّمه للصفحة (window.Sakina)

- `pickAdhan()` — يفتح ملفات الموبايل تختار ملف أذان، والإذن محفوظ فبيفضل بعد الريستارت
- `adhanName()` — اسم الملف المختار، فاضي لو مفيش
- `clearAdhan()` — يرجع للأذان المدمج
- `previewAdhan()` / `stopAdhan()` — تسمعه قبل ما تحفظه
- `openReliability()` — يفتح شاشة إذن التنبيهات
- التطبيق بينادي `window.SakinaAdhanPicked(name)` بعد ما المستخدم يختار ملف

## بناء

محتاج JDK 17 وAndroid SDK (compileSdk 36).

```bash
# الأصول: انسخ ملفات الموقع من جذر المستودع
mkdir -p app/src/main/assets/www
cp ../index.html ../engine.js ../sw.js ../manifest.webmanifest ../icon-192.png ../icon-512.png ../icon.svg app/src/main/assets/www/
cp -r ../fonts app/src/main/assets/www/

# الأيقونات: نفس أيقونة الموقع
mkdir -p app/src/main/res/drawable app/src/main/res/mipmap-xhdpi
cp ../icon-512.png app/src/main/res/drawable/ic_launcher.png
cp ../icon-512.png app/src/main/res/mipmap-xhdpi/ic_launcher.png

# خط أرقام الويدجت (عربي-هندي): الملف مخزّن base64 لأن محرر جيت هَب مش بياخد ملفات بايناري
mkdir -p app/src/main/res/font
base64 -d app/src/main/res/font-b64/widget_digits.ttf.b64 > app/src/main/res/font/widget_digits.ttf

# صوت الأذان: التطبيق مش بيدمغ أي صوت دلوقتي. أي ملف mp3 تحطه في
# app/src/main/assets/adhan/ بيظهر في اختيار «صوت الأذان» تلقائيًا (من غير تعديل كود)،
# والاسم والرخصة بيتكتبوا في سطر جوه app/src/main/assets/adhan/voices.txt بالشكل:
#   key|الاسم|سطر الرخصة
# وملف adhan.mp3 في جذر المستودع هو اللي الموقع بيحمّله، لو حبيت تحط صوت هناك كمان.
mkdir -p app/src/main/assets/adhan

./gradlew assembleRelease
```

التوقيع بمفتاح `sakina` (نفس المفتاح في كل الإصدارات عشان التحديث يتركب فوق القديم من غير ما يمسح البيانات).

## الملفات البايناري في المستودع

المحرر على جيت هَب مش بياخد ملفات بايناري، فكلها بتوصل base64 وبتتفك في مكانها:

| المخزّن | بيتفك في | مين بيفكّه |
| --- | --- | --- |
| `adhan-b64/*.b64` (اختياري) | أصوات الأذان في الجذر | `.github/workflows/binary-assets.yml` |
| `theme-b64/theme.tar.gz.b64` | `fonts/*.woff2` و`assets/sky.jpg` | `.github/workflows/binary-assets.yml` |
| `android-native/app/src/main/res/font-b64/widget_digits.ttf.b64` | `res/font/widget_digits.ttf` | خطوة التحضير في بناء التطبيق |

`android-native.yml` بيبني ويتحقق بس، ومش بينشر أي ملف في الريلز — النشر بيتعمل من نسخة موقّعة بمفتاح `sakina` المعروف، عشان البناء الآلي ما يستبدلش ملف الإصدار بمفتاح تاني ويكسر التحديث.

الإصدار الحالي: 1.2.8 (versionCode 11).
