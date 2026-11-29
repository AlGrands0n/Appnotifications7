# MOMENTO – Smart Reminder & Alarm (Phase 1)

Native Android app in Kotlin, Jetpack Compose, Room and AlarmManager. Arabic is the default language (full RTL), with English also supported.

**Status:** All Phase 1 features are implemented. The domain layer has 65 JVM unit tests, and they pass. The Android and Compose code has not been compiled in the build environment, because the Android SDK was not available there. The CI build is the real check; run `./gradlew testDebugUnitTest assembleDebug` to verify it.

## Implemented in Phase 1

- **Reminders:** create, edit and view. Fields: title, description, notes, category, color, priority, favorite, all-day, date, time and a reminder sound.
- **Quick add:** type or speak a sentence in English or Arabic. The app reads the title, date, time and repeat rule and shows them for review before anything is saved. Parsing works offline with fixed rules, and it never picks a time that has already passed. Speech input uses the device's own speech recognizer.
- **Alerts:** up to 5 per reminder, each scheduled as its own exact alarm. Snooze, complete and dismiss from the notification or the full-screen alarm screen.
- **Repeats:** none, daily, weekdays, weekends, weekly, selected weekdays, every 2 weeks, monthly, yearly, and every N days, weeks or months. The series ends on a chosen date or never. A single occurrence can be skipped, and a reminder can be paused.
- **Rescheduling:** alarms are rebuilt after a reboot, an app update, or a time-zone or clock change.
- **Audio library:** import audio files through the system file picker, sort them into categories (classical, relaxing, nature, electronic, motivational, traditional, gentle, custom), preview them, rename them and delete them. A reminder can use one of them. The alarm screen plays it with the alarm volume, loop and fade-in settings.
- **Dashboard:** the next reminder with a countdown, today's progress, the day's counts, a seven-day strip, a daily summary card, and the overdue, important and recent lists. Sections can be shown, hidden and reordered in Settings. The header and the permission banner are always shown.
- **Daily summary:** an optional notification at a time you choose, with the number of reminders done, missed and due tomorrow.
- **Calendar:** day, week, month and year views, with a category filter. The week starts on Saturday by default, and you can change that in Settings.
- **Bulk actions:** long-press a reminder in any list to select several. Then complete them, archive them, move them to the trash, restore them, or delete them forever.
- **Lock:** an optional PIN, stored as a salted PBKDF2 hash. On devices with strong biometrics, you can also unlock with a fingerprint or face through BiometricPrompt. The app locks when it goes to the background.
- **Widgets:** a "next reminder" widget and a "quick add" widget.
- **Onboarding:** a short setup on first launch that covers notifications, exact alarms, battery use, and an optional PIN.
- **Screens:** Dashboard, Today, Upcoming, Overdue, Completed, Favorites, Important, Recurring, Calendar, Statistics, Categories, Audio library, Archive, Trash, reminder detail, editor, Settings and About. The side menu has all 17 entries from the spec.
- **Statistics:** completion rate, plus scheduled, completed and missed occurrences for the last 7 days, the last 30 days, or this month so far.
- **Calendar export:** Settings saves an `.ics` file with occurrences from 30 days ago to one year ahead. Each occurrence becomes an event with its alerts.
- **Settings:** Arabic or English; light, dark or system theme; 12-hour or 24-hour clock; text size in four steps; first day of the week; snooze length; alarm volume, loop and fade-in; the daily summary; PIN and biometric unlock; a permission checklist with links to fix each item; the data tools below; and links to the audio library and About.
- **Backup and restore:** Settings creates one JSON file with reminders, categories, repeat rules, completions, skipped occurrences and the audio list (names, links and categories, but not the audio files). The file is checked before anything changes. Restore replaces all data after a confirmation that shows the counts. Import adds the reminders from a file as new items and keeps existing data.
- **Data:** a local Room database, schema version 2. Version 1 upgrades through a migration that adds the audio table. There are 10 default categories.

## Not implemented yet

- Quick add creates a reminder with a title, date, time, repeat rule and sound. The other fields (description, notes, alerts, priority and color) are set in the editor after saving.
- Audio files are not copied into the app or into backups. Only their names and links are kept.
- The app does not request the internet permission. So there is no cloud sync, no sharing service, and no speech engine of its own.

## Android limits

- **Exact alarms** need user permission on Android 12 and later. Battery optimization and aggressive phone makers can still delay alarms. Settings shows the status of each permission and links to fix it.
- **Full-screen alarms** on Android 14 and later need the user to allow full-screen intents. Without that permission, the reminder appears as a normal notification.
- **Custom sounds:** by design, the notification of a reminder with a custom sound is silent, and the sound plays only on the alarm screen. If full-screen alarms are not allowed, that reminder is silent.
- **Audio access:** Android keeps access to an imported file through a saved content link. If the file is deleted or the link is lost, the reminder falls back to the default sound.
- **Daily summary** uses an inexact alarm, so it can arrive a few minutes late.
- **The next-reminder widget** refreshes when the data changes and at least every 30 minutes, the shortest interval Android allows for scheduled widget updates.
- **Speech input** depends on the device's speech recognizer. If none is installed, the speech button is disabled and shows a message.
- **PIN:** there is no recovery. If the PIN is forgotten, the only way to remove the lock is to clear the app's data, which also deletes the reminders.
- **Calendar export and backups** write and read through the system file picker, so the user chooses the location. The app requests no storage permission.
- **Backup validation** checks the format, version, field types, enum values, ranges and references before any change. Problem messages are shown in English.

## Verification

- **65 JUnit tests pass**, run outside Gradle with Kotlin 2.0.21 and JUnit 4.13.2:
  - Backup format: 19 tests (JSON escapes and Arabic text, a full encode and decode round trip, a byte-order mark and unknown fields, audio section, and errors for foreign files, newer versions, bad enum values, missing fields, dangling references, duplicate ids, zero ids, missing categories and too many alerts).
  - Natural language: 15 tests (English and Arabic sentences, tashkeel, Arabic-Indic digits, alef and taa variants, and never choosing a past time).
  - Recurrence engine: 8 tests (COUNT, excluded days, until dates, weekday selection, month-end clamping, completed occurrences, and alert timing).
  - ICS export and statistics: 6 tests (an event per occurrence in UTC, text escaping, line folding that keeps Arabic characters intact, and the completed, missed, excluded and paused counts).
  - Dashboard layout: 5 tests. PIN hashing: 5 tests. Week calendar: 4 tests. Daily summary: 3 tests.
- **Android and Compose code:** not compiled in this environment, because the Android SDK and dependency downloads were unavailable. The app sources were checked with the Kotlin compiler, and no syntax errors were reported. The CI build is the real check for types and resources.
- **String resources:** English and Arabic define the same 332 keys, and every string the code uses exists in both files.

## Build

- **Android Studio:** open the project, let it sync, then run the `app` configuration.
- **Command line (JDK 17):** `./gradlew testDebugUnitTest assembleDebug`. The APK is written to `app/build/outputs/apk/debug/`.
- **CI:** `.github/workflows/android.yml` runs the unit tests, builds the debug APK, and uploads it as the `momento-debug-apk` artifact.

---

# مومنتو – منبّه وتذكيرات ذكي (المرحلة الأولى)

تطبيق أندرويد أصلي بلغة Kotlin وJetpack Compose وRoom وAlarmManager. اللغة الافتراضية هي العربية مع دعم كامل للكتابة من اليمين إلى اليسار، والإنجليزية مدعومة أيضًا.

**الحالة:** اكتملت ميزات المرحلة الأولى. طبقة المنطق فيها 65 اختبار JVM، وجميعها تمر. كود أندرويد وComposable لم يُترجم في بيئة العمل لأن Android SDK غير متوفر هناك. بناء CI هو الفحص الحقيقي؛ شغّل `./gradlew testDebugUnitTest assembleDebug` للتحقق.

## ما تم تنفيذه في المرحلة الأولى

- **التذكيرات:** إنشاء وتعديل وعرض. الحقول: العنوان والوصف والملاحظات والفئة واللون والأولوية والمفضلة وطوال اليوم والتاريخ والوقت وصوت التذكير.
- **الإضافة السريعة:** اكتب جملة أو قلها بالعربية أو الإنجليزية. يستخرج التطبيق العنوان والتاريخ والوقت وقاعدة التكرار ويعرضها للمراجعة قبل أي حفظ. التحليل يعمل دون إنترنت بقواعد ثابتة، ولا يختار وقتًا مضى. الإدخال الصوتي يستخدم خدمة التعرف على الكلام في الجهاز نفسه.
- **التنبيهات:** حتى 5 لكل تذكير، ولكل تنبيه منبّه دقيق مستقل. يمكن الغفوة أو الإنجاز أو الإغلاق من الإشعار أو من شاشة المنبّه الكاملة.
- **التكرار:** بدون تكرار، يوميًا، أيام العمل، عطلة نهاية الأسبوع، أسبوعيًا، أيام محددة، كل أسبوعين، شهريًا، سنويًا، وكل N أيام أو أسابيع أو أشهر. تنتهي السلسلة في تاريخ تختاره أو لا تنتهي. يمكن تخطي تكرار واحد أو إيقاف التذكير مؤقتًا.
- **إعادة الجدولة:** تُعاد بناء المنبّهات بعد إعادة التشغيل أو تحديث التطبيق أو تغيير المنطقة الزمنية أو الساعة.
- **مكتبة الصوت:** استيراد ملفات الصوت عبر منتقي الملفات في النظام، وتصنيفها (كلاسيكي، استرخاء، طبيعة، إلكتروني، تحفيزي، تراثي، هادئ، مخصص)، ومعاينتها وإعادة تسميتها وحذفها. يمكن للتذكير أن يستخدم أحدها، وتعمل شاشة المنبّه بإعدادات مستوى الصوت والتكرار والتلاشي التدريجي.
- **لوحة التحكم:** التذكير القادم مع عدّ تنازلي، وتقدّم اليوم، وأعداد اليوم، وشريط الأسبوع، وبطاقة الملخص اليومي، وقوائم المتأخرة والمهمة والأخيرة. يمكن إظهار الأقسام وإخفاؤها وترتيبها من الإعدادات. يظهر الرأس وشريط الأذونات دائمًا.
- **الملخص اليومي:** إشعار اختياري في الوقت الذي تحدده، يعرض عدد التذكيرات المنجزة والفائتة وعدد تذكيرات الغد.
- **التقويم:** عروض يوم وأسبوع وشهر وسنة، مع فلتر للفئات. يبدأ الأسبوع يوم السبت افتراضيًا، ويمكن تغييره من الإعدادات.
- **الإجراءات الجماعية:** اضغط مطولًا على تذكير في أي قائمة لتحديد عدة تذكيرات. ثم أنجزها أو أرشفها أو انقلها إلى المهملات أو استعدها أو احذفها نهائيًا.
- **القفل:** رمز PIN اختياري يُخزَّن كتجزئة PBKDF2 مملّحة. وعلى الأجهزة التي تدعم البصمة القوية يمكن الفتح بالبصمة أو الوجه عبر BiometricPrompt. يُقفل التطبيق عند انتقاله إلى الخلفية.
- **الأدوات (Widgets):** أداة "التذكير القادم" وأداة "إضافة سريعة".
- **شاشة الترحيب:** إعداد قصير عند أول تشغيل يغطي الإشعارات والمنبهات الدقيقة واستخدام البطارية، ورمز PIN اختياري.
- **الشاشات:** لوحة التحكم، اليوم، القادمة، المتأخرة، المكتملة، المفضلة، المهمة، المتكررة، التقويم، الإحصائيات، الفئات، مكتبة الصوت، الأرشيف، المهملات، تفاصيل التذكير، المحرر، الإعدادات، وحول التطبيق. تحتوي القائمة الجانبية على البنود الـ17 الواردة في المواصفات.
- **الإحصائيات:** نسبة الإنجاز، والمواعيد المجدولة والمنجزة والفائتة لآخر 7 أيام، أو آخر 30 يومًا، أو هذا الشهر حتى الآن.
- **تصدير التقويم:** من الإعدادات يمكن حفظ ملف `.ics` يحتوي على المواعيد من قبل 30 يومًا حتى سنة قادمة. كل موعد يصبح حدثًا مع تنبيهاته.
- **الإعدادات:** العربية أو الإنجليزية، سمة فاتحة أو داكنة أو حسب النظام، وتنسيق الوقت 12 أو 24 ساعة، وحجم النص بأربع مراحل، وأول يوم في الأسبوع، ومدة الغفوة، ومستوى صوت المنبّه والتكرار والتلاشي التدريجي، والملخص اليومي، ورمز PIN والبصمة، وقائمة أذونات مع روابط لإصلاح كل بند، وأدوات البيانات، وروابط لمكتبة الصوت وحول التطبيق.
- **النسخ الاحتياطي والاستعادة:** يمكن من الإعدادات إنشاء ملف نسخة واحد بصيغة JSON يحتوي على التذكيرات والفئات وقواعد التكرار والإنجازات والتكرارات المتجاوزة وقائمة الأصوات (الأسماء والروابط والفئات، دون ملفات الصوت نفسها). يُفحص الملف قبل أي تغيير. الاستعادة تستبدل كل البيانات بعد تأكيد يعرض الأعداد. الاستيراد يضيف تذكيرات الملف كعناصر جديدة ويُبقي البيانات الحالية.
- **البيانات:** قاعدة بيانات Room محلية بالإصدار 2. والترقية من الإصدار 1 تتم بترحيل يضيف جدول الصوت. مع 10 فئات افتراضية.

## غير منفّذ بعد

- الإضافة السريعة تُنشئ تذكيرًا بالعنوان والتاريخ والوقت وقاعدة التكرار والصوت. الحقول الأخرى (الوصف والملاحظات والتنبيهات والأولوية واللون) تُضبط في المحرر بعد الحفظ.
- ملفات الصوت لا تُنسخ إلى داخل التطبيق ولا إلى النسخ الاحتياطية، وإنما تُحفظ أسماؤها وروابطها فقط.
- التطبيق لا يطلب صلاحية الإنترنت، لذلك لا توجد مزامنة سحابية ولا خدمة مشاركة ولا محرك كلام خاص به.

## قيود أندرويد

- **المنبّهات الدقيقة** تحتاج إذنًا من المستخدم في أندرويد 12 وما بعده. تحسين البطارية وشركات الهواتف التي توقف التطبيقات بقوة قد تؤخر المنبّهات. تعرض الإعدادات حالة كل إذن وتربطك بما يُصلحه.
- **المنبّهات بملء الشاشة** في أندرويد 14 وما بعده تحتاج أن يسمح المستخدم بالإشعارات بملء الشاشة. بدون هذا الإذن يظهر التذكير كإشعار عادي.
- **أصوات التذكير المخصصة:** إشعار التذكير الذي له صوت مخصص يصدر بلا صوت بالتصميم، لأن الصوت يُشغَّل في شاشة المنبّه فقط. إذا لم يُسمح بالمنبّهات بملء الشاشة، يكون ذلك التذكير صامتًا.
- **الوصول إلى ملف الصوت:** يحتفظ أندرويد بحق الوصول إلى الملف المستورد عبر رابط محفوظ. إذا حُذف الملف أو فُقد الرابط، يعود التذكير إلى الصوت الافتراضي.
- **الملخص اليومي** يستخدم منبّهًا غير دقيق، لذلك قد يصل متأخرًا بضع دقائق.
- **أداة التذكير القادم** تتحدث عند تغيّر البيانات وعلى الأقل كل 30 دقيقة، وهي أقصر فترة يسمح بها أندرويد للتحديث المجدول.
- **الإدخال الصوتي** يعتمد على خدمة التعرف على الكلام في الجهاز. إذا لم تكن مثبتة، يتعطل زر الصوت ويظهر ما يوضح ذلك.
- **رمز PIN:** لا توجد طريقة لاستعادته. إذا نُسي، فالطريقة الوحيدة لإزالة القفل هي مسح بيانات التطبيق، وذلك يحذف التذكيرات أيضًا.
- **تصدير التقويم والنسخ الاحتياطية** تتم عبر منتقي الملفات في النظام، لذا يختار المستخدم المكان. لا يطلب التطبيق إذن التخزين.
- **فحص النسخة الاحتياطية** يتحقق من الصيغة والإصدار وأنواع الحقول والقيم المسموحة والنطاقات والمراجع قبل أي تغيير. رسائل المشكلات تظهر بالإنجليزية.

## التحقق

- **65 اختبار JUnit تمر**، تُشغَّل خارج Gradle بـKotlin 2.0.21 وJUnit 4.13.2:
  - تنسيق النسخة الاحتياطية: 19 اختبارًا (هروب نصوص JSON والنص العربي، ودورة ترميز وفك كاملة، وعلامة BOM والحقول غير المعروفة، وقسم الصوت، وأخطاء الملفات الأجنبية والإصدارات الأحدث والقيم والحقول الناقصة والمراجع المعلّقة والمعرّفات المكررة والفئات الناقصة وتجاوز عدد التنبيهات).
  - اللغة الطبيعية: 15 اختبارًا (جمل إنجليزية وعربية، والتشكيل، والأرقام الهندية، وأشكال الألف والتاء، وعدم اختيار وقت مضى).
  - محرك التكرار: 8 اختبارات (التكرار المحدود بعدد، والتواريخ المستثناة، وتاريخ الانتهاء، واختيار أيام الأسبوع، وتثبيت نهاية الشهر، والتكرارات المكتملة، وتوقيت التنبيه).
  - تصدير ICS والإحصائيات: 6 اختبارات (حدث لكل موعد بتوقيت UTC، وهروب النصوص، وطيّ الأسطر مع الحفاظ على الحروف العربية، وعدد المواعيد المنجزة والفائتة والمستثناة والمتوقفة).
  - تخطيط لوحة التحكم: 5 اختبارات. تجزئة PIN: 5 اختبارات. تقويم الأسبوع: 4 اختبارات. الملخص اليومي: 3 اختبارات.
- **كود أندرويد وCompose:** لم يُترجم في هذه البيئة لأن أدوات Android SDK وتنزيل المكتبات غير متاحة. فُحصت ملفات التطبيق بمترجم Kotlin ولم يُبلَّغ عن أخطاء صياغة. بناء CI هو الفحص الحقيقي للأنواع والموارد.
- **موارد النصوص:** العربية والإنجليزية تعرّفان نفس 332 مفتاحًا، وكل نص يستخدمه الكود موجود في الملفين.

## البناء

- **Android Studio:** افتح المشروع وانتظر المزامنة ثم شغّل إعداد `app`.
- **سطر الأوامر (JDK 17):** `./gradlew testDebugUnitTest assembleDebug`. يُكتب ملف APK في `app/build/outputs/apk/debug/`.
- **CI:** ملف `.github/workflows/android.yml` يشغّل اختبارات الوحدات، ويبني APK للنسخة التجريبية، ويرفعه كعنصر `momento-debug-apk`.
