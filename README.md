# MOMENTO – Smart Reminder & Alarm (Phase 1)

Native Android app in Kotlin, Jetpack Compose, Room and AlarmManager. Arabic is the default language (full RTL), with English also supported.

**Status:** Phase 1. The domain layer is unit-tested. The Android and Compose code has not been compiled yet; run the CI workflow or `./gradlew assembleDebug` to verify it.

## Implemented in Phase 1

- **Reminders:** create, edit and view. Fields: title, description, notes, category, color, priority, favorite, all-day, date and time.
- **Alerts:** up to 5 per reminder, each scheduled as its own exact alarm. Snooze, complete and dismiss from the notification or the full-screen alarm screen.
- **Repeats:** none, daily, weekdays, weekends, weekly, selected weekdays, every 2 weeks, monthly, yearly, and every N days, weeks or months. The series ends on a chosen date or never. A single occurrence can be skipped, and a reminder can be paused.
- **Rescheduling:** alarms are rebuilt after a reboot, an app update, or a time-zone or clock change.
- **Screens:** Dashboard, Today, Upcoming, Overdue, Completed, Favorites, Important, Recurring, Calendar (month view), Statistics, Categories, Archive, Trash, reminder detail, editor, and Settings.
- **Statistics:** completion rate, plus scheduled, completed and missed occurrences for the last 7 days, the last 30 days, or this month so far.
- **Calendar export:** Settings saves an `.ics` file with occurrences from 30 days ago to one year ahead. Each occurrence becomes an event with its alerts.
- **Settings:** Arabic or English, light, dark or system theme, snooze length, a permission checklist with links to fix each item, and the data tools below.
- **Backup and restore:** Settings creates one JSON file with reminders, categories, repeat rules, completions and skipped occurrences. The file is checked before anything changes. Restore replaces all data after a confirmation that shows the counts. Import adds the reminders from a file as new items and keeps existing data.
- **Data:** local Room database (schema version 1) with 10 default categories.

## Not implemented yet

- Audio studio, custom alarm sounds, audio import and playback. Backups contain no audio files or audio references until this exists.
- Voice and natural-language input
- Home-screen widgets
- PIN or biometric lock
- Daily, weekly and yearly calendar views
- Dashboard customization, bulk actions, onboarding, and a missed-alarm summary
- Room migrations (the schema is still version 1)
- The sidebar has 15 of the 17 entries in the spec

## Android limits

- **Exact alarms** need user permission on Android 12 and later. Battery optimization and aggressive phone makers can still delay alarms. Settings shows the status of each permission and links to fix it.
- **Full-screen alarms** on Android 14 and later need the user to allow full-screen intents. Without that permission, the reminder appears as a normal notification.
- **Calendar export and backups** write and read through the system file picker, so the user chooses the location. The app requests no storage permission.
- **Backup validation** checks the format, version, field types, enum values, ranges and references before any change. Problem messages are shown in English.

## Verification

- **Recurrence engine:** 8 JUnit tests pass (COUNT, excluded days, until dates, weekday selection, month-end clamping, completed occurrences, and alert timing).
- **ICS export and statistics:** 6 JUnit tests pass (event per occurrence in UTC, text escaping, line folding that keeps Arabic characters intact, and the completed, missed, excluded and paused counts).
- **Backup format:** 16 JUnit tests pass (JSON escapes and Arabic text, a full encode and decode round trip, a byte-order mark and unknown fields, and errors for foreign files, newer versions, bad enum values, missing fields, dangling references, duplicate ids, zero ids, missing categories and too many alerts).
- **How they were run:** Kotlin 2.0.21 and JUnit 4.13.2 outside Gradle, 30 tests in total.
- **Android and Compose code:** not compiled in this environment, because the Android SDK and dependency downloads were unavailable. All app sources parse cleanly with the Kotlin compiler, and the CI build is the real check for types and resources.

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
- **الشاشات:** لوحة التحكم، اليوم، القادمة، المتأخرة، المكتملة، المفضلة، المهمة، المتكررة، التقويم (عرض شهري)، الإحصائيات، الفئات، الأرشيف، المهملات، تفاصيل التذكير، المحرر، والإعدادات.
- **الإحصائيات:** نسبة الإنجاز، والمواعيد المجدولة والمنجزة والفائتة لآخر 7 أيام، أو آخر 30 يومًا، أو هذا الشهر حتى الآن.
- **تصدير التقويم:** من الإعدادات يمكن حفظ ملف `.ics` يحتوي على المواعيد من قبل 30 يومًا حتى سنة قادمة. كل موعد يصبح حدثًا مع تنبيهاته.
- **الإعدادات:** العربية أو الإنجليزية، سمة فاتحة أو داكنة أو حسب النظام، مدة الغفوة، وقائمة أذونات مع روابط لإصلاح كل بند، وأدوات البيانات أدناه.
- **النسخ الاحتياطي والاستعادة:** يمكن من الإعدادات إنشاء ملف نسخة واحد بصيغة JSON يحتوي على التذكيرات والفئات وقواعد التكرار والإنجازات والتكرارات المتجاوزة. يُفحص الملف قبل أي تغيير. الاستعادة تستبدل كل البيانات بعد تأكيد يعرض الأعداد. الاستيراد يضيف تذكيرات الملف كعناصر جديدة ويُبقي البيانات الحالية.
- **البيانات:** قاعدة بيانات Room محلية (الإصدار 1) مع 10 فئات افتراضية.

## غير منفّذ بعد

- استوديو الصوت، وأصوات منبّه مخصصة، واستيراد الصوت وتشغيله. النسخ الاحتياطية لا تحتوي على ملفات صوت أو مراجع صوتية قبل وجوده.
- الإدخال الصوتي واللغة الطبيعية
- الأدوات (Widgets) على الشاشة الرئيسية
- قفل بالرمز السري أو بالبصمة
- عروض التقويم اليومية والأسبوعية والسنوية
- تخصيص لوحة التحكم، والإجراءات الجماعية، وشاشة الترحيب، وملخص المنبّهات الفائتة
- ترحيلات Room (المخطط ما زال الإصدار 1)
- القائمة الجانبية تحتوي على 15 بندًا من أصل 17 في المواصفات

## قيود أندرويد

- **المنبّهات الدقيقة** تحتاج إذنًا من المستخدم في أندرويد 12 وما بعده. تحسين البطارية وشركات الهواتف التي توقف التطبيقات بقوة قد تؤخر المنبّهات. تعرض الإعدادات حالة كل إذن وتربطك بما يُصلحه.
- **المنبّهات بملء الشاشة** في أندرويد 14 وما بعده تحتاج أن يسمح المستخدم بالإشعارات بملء الشاشة. بدون هذا الإذن يظهر التذكير كإشعار عادي.
- **تصدير التقويم والنسخ الاحتياطية** تتم عبر منتقي الملفات في النظام، لذا يختار المستخدم المكان. لا يطلب التطبيق إذن التخزين.
- **فحص النسخة الاحتياطية** يتحقق من الصيغة والإصدار وأنواع الحقول والقيم المسموحة والنطاقات والمراجع قبل أي تغيير. رسائل المشكلات تظهر بالإنجليزية.

## التحقق

- **محرك التكرار:** 8 اختبارات JUnit تمر (التكرار المحدود بعدد، والتواريخ المستثناة، وتاريخ الانتهاء، واختيار أيام الأسبوع، وتثبيت نهاية الشهر، والتكرارات المكتملة، وتوقيت التنبيه).
- **تصدير ICS والإحصائيات:** 6 اختبارات JUnit تمر (حدث لكل موعد بتوقيت UTC، وهروب النصوص، وطيّ الأسطر مع الحفاظ على الحروف العربية، وعدد المواعيد المنجزة والفائتة والمستثناة والمتوقفة).
- **تنسيق النسخة الاحتياطية:** 16 اختبار JUnit تمر (هروب نصوص JSON والنص العربي، ودورة ترميز وفك كاملة، وعلامة BOM والحقول غير المعروفة، وأخطاء الملفات الأجنبية والإصدارات الأحدث والقيم والحقول الناقصة والمراجع المعلّقة والمعرّفات المكررة).
- **طريقة التشغيل:** Kotlin 2.0.21 وJUnit 4.13.2 خارج Gradle، بإجمالي 30 اختبارًا.
- **كود أندرويد وCompose:** لم يُترجم في هذه البيئة لأن أدوات Android SDK وتنزيل المكتبات غير متاحة. جميع ملفات التطبيق تُحلَّل بنجاح بمترجم Kotlin، وبناء CI هو الفحص الحقيقي للأنواع والموارد.

## البناء

- **Android Studio:** افتح المشروع وانتظر المزامنة ثم شغّل إعداد `app`.
- **سطر الأوامر (JDK 17):** `./gradlew testDebugUnitTest assembleDebug`. يُكتب ملف APK في `app/build/outputs/apk/debug/`.
- **CI:** ملف `.github/workflows/android.yml` يشغّل اختبارات الوحدات، ويبني APK للنسخة التجريبية، ويرفعه كعنصر `momento-debug-apk`.
