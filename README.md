# MOMENTO – Smart Reminder & Alarm (Phase 1)

Native Android app in Kotlin, Jetpack Compose, Room and AlarmManager. Arabic is the default language (full RTL), with English also supported.

**Status:** Phase 1. The domain layer is unit-tested. The Android and Compose code has not been compiled yet; run the CI workflow or `./gradlew assembleDebug` to verify it.

## Implemented in Phase 1

- **Reminders:** create, edit and view. Fields: title, description, notes, category, color, priority, favorite, all-day, date and time.
- **Alerts:** up to 5 per reminder, each scheduled as its own exact alarm. Snooze, complete and dismiss from the notification or the full-screen alarm screen.
- **Repeats:** none, daily, weekdays, weekends, weekly, selected weekdays, every 2 weeks, monthly, yearly, and every N days, weeks or months. The series ends on a chosen date or never. A single occurrence can be skipped, and a reminder can be paused.
- **Rescheduling:** alarms are rebuilt after a reboot, an app update, or a time-zone or clock change.
- **Screens:** Dashboard, Today, Upcoming, Overdue, Completed, Favorites, Important, Recurring, Calendar (month view), Categories, Archive, Trash, reminder detail, editor, and Settings.
- **Settings:** Arabic or English, light, dark or system theme, snooze length, and a permission checklist with links to fix each item.
- **Data:** local Room database (schema version 1) with 10 default categories.

## Not implemented yet

- Audio studio, custom alarm sounds, audio import and playback
- Voice and natural-language input
- Home-screen widgets
- Backup and restore (JSON and ICS)
- PIN or biometric lock
- Statistics
- Daily, weekly and yearly calendar views
- Dashboard customization, bulk actions, onboarding, and a missed-alarm summary
- Room migrations (the schema is still version 1)
- The sidebar has 14 of the 17 entries in the spec

## Android limits

- **Exact alarms** need user permission on Android 12 and later. Battery optimization and aggressive phone makers can still delay alarms. Settings shows the status of each permission and links to fix it.
- **Full-screen alarms** on Android 14 and later need the user to allow full-screen intents. Without that permission, the reminder appears as a normal notification.

## Verification

- **Recurrence engine:** 8 JUnit tests pass (COUNT, excluded days, until dates, weekday selection, month-end clamping, completed occurrences, and alert timing). They were run with Kotlin 2.0.21 and JUnit 4.13.2 outside Gradle.
- **Android and Compose code:** not compiled in this environment, because the Android SDK and dependency downloads were unavailable.

## Build

- **Android Studio:** open the project, let it sync, then run the `app` configuration.
- **Command line (JDK 17):** `./gradlew testDebugUnitTest assembleDebug`. The APK is written to `app/build/outputs/apk/debug/`.
- **CI:** `.github/workflows/android.yml` runs the unit tests, builds the debug APK, and uploads it as the `momento-debug-apk` artifact.

---

# مومنتو – منبّه وتذكيرات ذكي (المرحلة الأولى)

تطبيق أندرويد أصلي بلغة Kotlin وJetpack Compose وRoom وAlarmManager. اللغة الافتراضية هي العربية مع دعم كامل للكتابة من اليمين إلى اليسار، والإنجليزية مدعومة أيضًا.

**الحالة:** المرحلة الأولى. طبقة المنطق مختبرة بالوحدات، أما كود أندرويد وComposable فلم يُترجم بعد. شغّل سير عمل CI أو الأمر `./gradlew assembleDebug` للتحقق.

## ما تم تنفيذه في المرحلة الأولى

- **التذكيرات:** إنشاء وتعديل وعرض. الحقول: العنوان والوصف والملاحظات والفئة واللون والأولوية والمفضلة وطوال اليوم والتاريخ والوقت.
- **التنبيهات:** حتى 5 لكل تذكير، ولكل تنبيه منبّه دقيق مستقل. يمكن الغفوة أو الإنجاز أو الإغلاق من الإشعار أو من شاشة المنبّه الكاملة.
- **التكرار:** بدون تكرار، يوميًا، أيام العمل، عطلة نهاية الأسبوع، أسبوعيًا، أيام محددة، كل أسبوعين، شهريًا، سنويًا، وكل N أيام أو أسابيع أو أشهر. تنتهي السلسلة في تاريخ تختاره أو لا تنتهي. يمكن تخطي تكرار واحد أو إيقاف التذكير مؤقتًا.
- **إعادة الجدولة:** تُعاد بناء المنبّهات بعد إعادة التشغيل أو تحديث التطبيق أو تغيير المنطقة الزمنية أو الساعة.
- **الشاشات:** لوحة التحكم، اليوم، القادمة، المتأخرة، المكتملة، المفضلة، المهمة، المتكررة، التقويم (عرض شهري)، الفئات، الأرشيف، المهملات، تفاصيل التذكير، المحرر، والإعدادات.
- **الإعدادات:** العربية أو الإنجليزية، سمة فاتحة أو داكنة أو حسب النظام، مدة الغفوة، وقائمة أذونات مع روابط لإصلاح كل بند.
- **البيانات:** قاعدة بيانات Room محلية (الإصدار 1) مع 10 فئات افتراضية.

## غير منفّذ بعد

- استوديو الصوت، وأصوات منبّه مخصصة، واستيراد الصوت وتشغيله
- الإدخال الصوتي واللغة الطبيعية
- الأدوات (Widgets) على الشاشة الرئيسية
- النسخ الاحتياطي والاستعادة (JSON وICS)
- قفل بالرمز السري أو بالبصمة
- الإحصائيات
- عروض التقويم اليومية والأسبوعية والسنوية
- تخصيص لوحة التحكم، والإجراءات الجماعية، وشاشة الترحيب، وملخص المنبّهات الفائتة
- ترحيلات Room (المخطط ما زال الإصدار 1)
- القائمة الجانبية تحتوي على 14 بندًا من أصل 17 في المواصفات

## قيود أندرويد

- **المنبّهات الدقيقة** تحتاج إذنًا من المستخدم في أندرويد 12 وما بعده. تحسين البطارية وشركات الهواتف التي توقف التطبيقات بقوة قد تؤخر المنبّهات. تعرض الإعدادات حالة كل إذن وتربطك بما يُصلحه.
- **المنبّهات بملء الشاشة** في أندرويد 14 وما بعده تحتاج أن يسمح المستخدم بالإشعارات بملء الشاشة. بدون هذا الإذن يظهر التذكير كإشعار عادي.

## التحقق

- **محرك التكرار:** 8 اختبارات JUnit تمر (التكرار المحدود بعدد، والتواريخ المستثناة، وتاريخ الانتهاء، واختيار أيام الأسبوع، وتثبيت نهاية الشهر، والتكرارات المكتملة، وتوقيت التنبيه). شُغّلت بـKotlin 2.0.21 وJUnit 4.13.2 خارج Gradle.
- **كود أندرويد وCompose:** لم يُترجم في هذه البيئة لأن أدوات Android SDK وتنزيل المكتبات غير متاحة.

## البناء

- **Android Studio:** افتح المشروع وانتظر المزامنة ثم شغّل إعداد `app`.
- **سطر الأوامر (JDK 17):** `./gradlew testDebugUnitTest assembleDebug`. يُكتب ملف APK في `app/build/outputs/apk/debug/`.
- **CI:** ملف `.github/workflows/android.yml` يشغّل اختبارات الوحدات، ويبني APK للنسخة التجريبية، ويرفعه كعنصر `momento-debug-apk`.
