# دليل خدمات اليمن — Serviseyem

تطبيق أندرويد متكامل مبني بلغة **Kotlin** و **Jetpack Compose** مع واجهة Material Design 3 وثيمات متعددة قابلة للتخصيص، يربط المستخدمين بمقدمي الخدمات، المتاجر، المطاعم، المراكز الطبية، العقارات، والوظائف في جميع محافظات اليمن.

## البنية والتقنيات
- **الواجهة:** Jetpack Compose + Material 3 + نظام ثيمات ثلاثي الأبعاد متعدد الألوان
- **الخلفية والمزامنة:** Firebase Firestore, Firebase Auth, Firebase Storage, Cloud Functions, FCM, Crashlytics, App Check
- **الخرائط والملاحة:** OpenStreetMap / Leaflet + Valhalla Routing + GPS Radar
- **الأمان:** تشفير محلي EncryptedSharedPreferences، تدرج صلاحيات المشرفين والأدمن، وتخزين آمن لبيانات الجلسة
- **البيئة:** Kotlin 2.x, JVM 21, Min SDK 26, Target SDK 35, Compile SDK 36

## البناء والتشغيل
1. افتح المشروع في **Android Studio** (JDK 21).
2. تأكد من وجود `app/google-services.json` وإعداد أسرار التوقيع عند التحضير للنشر على Google Play.
3. شغّل بناء التصحيح أو الإصدار عبر Gradle:
   - `gradle :app:assembleDebug`
   - `gradle :app:assembleRelease`
