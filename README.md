# 🐉 DRAGON REMINDER – Smart Alarm & Reminder

تطبيق أندرويد Native (Kotlin + Jetpack Compose + Material 3) لتسجيل المواعيد والمهام والاتصالات، مع منبه حقيقي يرن حتى تضغط إيقاف — حتى لو كان التطبيق مغلقاً أو الشاشة مقفولة أو أُعيد تشغيل الهاتف.

- الحد الأدنى: Android 8.0 (API 26) — الهدف: Android 15 (API 35)
- بلا إنترنت، بلا حساب، كل البيانات على الهاتف (Room + DataStore)

---

## طريقة 1: بناء الـ APK على GitHub (بدون تثبيت أي شيء على حاسوبك)

1. أنشئ حساباً على github.com ثم مستودعاً جديداً **Private** باسم `DragonReminder`.
2. ارفع محتويات هذا المجلد (Add file ← Upload files). تأكد أن مجلد `.github` رُفع أيضاً
   (إذا لم يظهر، أنشئ الملف `.github/workflows/build-apk.yml` يدوياً من Add file ← Create new file والصق محتواه).
3. افتح تبويب **Actions** — سيبدأ البناء تلقائياً (حوالي 5–8 دقائق).
4. عند ظهور ✅ افتح التشغيل ← أسفل الصفحة **Artifacts** ← حمّل `DragonReminder-debug-apk`.
5. فك الضغط على الهاتف وثبّت `app-debug.apk` (اسمح بـ«تثبيت التطبيقات من مصادر غير معروفة»).

**للنسخة Release الموقّعة:** أضف الأسرار الأربعة الموضحة في ملف `README-signing-key.txt`
(Settings ← Secrets and variables ← Actions)، ثم من تبويب Actions اضغط **Run workflow**.
سيظهر Artifact إضافي اسمه `DragonReminder-release-apk`.

> ⚠️ لا ترفع ملفات المفتاح (`.jks` / `keystore.properties`) إلى المستودع أبداً.

## طريقة 2: Android Studio

1. ثبّت Android Studio (Ladybug أو أحدث) وافتح المجلد `DragonReminder`.
2. انتظر Gradle Sync.
3. **Debug:** `Build ← Build App Bundle(s) / APK(s) ← Build APK(s)`
   أو في الطرفية: `./gradlew assembleDebug`
   الناتج: `app/build/outputs/apk/debug/app-debug.apk`
4. **Release موقّع:** انسخ `dragon-release.jks` و `keystore.properties` إلى جذر المشروع ثم:
   `./gradlew assembleRelease` ← الناتج: `app/build/outputs/apk/release/app-release.apk`
5. الاختبارات: `./gradlew testDebugUnitTest`

> نسخة Debug تُثبَّت باسم حزمة مختلف (`com.dragon.reminder.debug`) فيمكن وجودها بجانب نسخة Release.
> التذكيرات منفصلة بين النسختين.

### نقل الـ APK إلى الهاتف
كابل USB، أو Google Drive، أو أرسله لنفسك على تيليجرام/واتساب ثم افتحه من الهاتف.

---

## بعد التثبيت (مهم جداً لضمان الرنين)
افتح ⚙️ **الإعدادات والصلاحيات** داخل التطبيق وفعّل كل ما عليه ⚠️:
1. الإشعارات
2. المنبهات الدقيقة
3. شاشة التنبيه الكاملة
4. الاستثناء من توفير البطارية
5. اتبع «نصيحة خاصة بهاتفك» (Xiaomi / Samsung / Huawei / OPPO / vivo / Infinix …)

ثم اضغط **«تذكير تجريبي بعد دقيقة»**.

## قائمة الاختبار اليدوي
| # | الاختبار | المتوقع |
|---|---|---|
| 1 | تذكير بعد دقيقة | يرن في الدقيقة نفسها + شاشة تنبيه |
| 2 | أغلق التطبيق من قائمة التطبيقات الأخيرة | يرن رغم ذلك |
| 3 | اقفل الشاشة | تضيء الشاشة وتظهر شاشة التنبيه فوق القفل |
| 4 | أعد تشغيل الهاتف قبل الموعد | يرن في موعده (تُعاد الجدولة تلقائياً) |
| 5 | غفوة | يسكت ثم يرن بعد المدة المختارة |
| 6 | إيقاف | يسكت الصوت والاهتزاز ويُنقل التذكير لـ«المكتملة» (أو لموعده التالي إن كان متكرراً) |
| 7 | تذكير برقم هاتف ← «اتصال الآن» | يسكت المنبه ويفتح لوحة الاتصال بالرقم، وأنت تضغط اتصال |
| 8 | ارفض الإشعارات | يظهر شريط أحمر في الرئيسية وشرح في الإعدادات |
| 9 | عدّل وقت تذكير مجدول | يرن في الوقت الجديد فقط، لا يرن في القديم |

---

## البنية التقنية
```
app/src/main/java/com/dragon/reminder/
├── DragonApp.kt                 Application + قنوات الإشعارات
├── data/      Room (Reminder, Dao, Database) + DataStore + Repository
├── domain/    الأنواع، التكرار (Recurrence)، تصنيف القوائم (Categorizer)
├── alarm/     AlarmScheduler (setAlarmClock) · AlarmReceiver · BootReceiver
│              AlarmService (Foreground: صوت متكرر + اهتزاز + WakeLock) · Notifications · Sounds
├── ui/        MainActivity (Navigation) · AlarmActivity (شاشة فوق القفل)
│              home/ · edit/ · settings/ · theme/ · components/
└── util/      الصلاحيات، التنسيق العربي، فرض اللغة العربية
```

**لماذا يرن بثقة؟**
- `AlarmManager.setAlarmClock()` — أدق نوع منبه، يتجاوز وضع Doze ويظهر رمز المنبه في شريط الحالة.
- عند الرنين: Foreground Service يشغّل الصوت على مسار **ALARM** بشكل متكرر حتى الإيقاف، مع اهتزاز وWakeLock، ويرفع صوت المنبه إن كان منخفضاً (قابل للإيقاف).
- إذا تعذر تشغيل النغمة المختارة يجرّب منبه الهاتف ثم صوت التنين المدمج — لا يرن صامتاً أبداً.
- `BootReceiver` يعيد جدولة كل التذكيرات بعد إعادة التشغيل/تحديث التطبيق/تغيير الوقت، ويُبلغك بالتذكيرات الفائتة.
- حماية من التكرار غير المقصود: كل منبه يحمل وقته، ويُتجاهل إن لم يطابق ما في قاعدة البيانات (حُذف/عُدّل/اكتمل).
- لا يعتمد على WorkManager إطلاقاً.

**الخصوصية:** لا صلاحية إنترنت، لا صلاحية CALL_PHONE (زر الاتصال يفتح لوحة الاتصال فقط)، `allowBackup=false`.
