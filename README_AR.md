# FORTEX STORE — ULTIMATE EDITION

نسخة تأسيسية موسعة لمتجر Android مستقل باسم FORTEX، باستخدام Kotlin وJetpack Compose وSupabase.

## المزايا الموجودة
- واجهة Android داكنة.
- عرض التطبيقات المنشورة والبحث عنها.
- تفاصيل التطبيق: الوصف والإصدار والتصنيف وسجل التغييرات.
- تسجيل دخول المدير عبر Supabase Auth.
- إضافة وتعديل وحذف التطبيقات وإخفاؤها أو نشرها.
- سياسات Row Level Security.
- جداول للتصنيفات والإصدارات وسجل الإدارة.
- اختبارات وحدات أولية وGitHub Actions لبناء APK.

## حدود النسخة بوضوح
هذه نسخة تأسيسية وليست منتجًا نهائيًا تم اختباره على جميع الأجهزة. واجهة الإدارة الحالية تدير بيانات التطبيقات الأساسية فقط؛ جداول التصنيفات والإصدارات وسجل التدقيق موجودة في قاعدة البيانات لكن واجهات إدارتها تحتاج تطويرًا إضافيًا. رفع APK مباشرة من التطبيق غير مفعّل؛ استخدم رابط HTTPS مباشرًا من استضافة موثوقة. لا يوجد تحديث تلقائي صامت أو دفع إلكتروني أو تقييمات أو إشعارات Push. لم يتم تأكيد نجاح بناء APK أو تشغيل الاختبارات على جهاز Android فعلي.

## الإعداد من الهاتف
1. أنشئ مشروعًا في Supabase.
2. افتح SQL Editor ونفّذ `supabase/schema.sql`.
3. من Authentication > Users أنشئ حساب المدير.
4. استبدل `YOUR_ADMIN_EMAIL` في آخر استعلام ببريد المدير ونفّذ استعلام UPDATE فقط.
5. من Project Settings > API انسخ Project URL ومفتاح anon/publishable فقط.
6. أنشئ مستودع GitHub وارفع ملفات المشروع.
7. من Settings > Secrets and variables > Actions أضف `SUPABASE_URL` و`SUPABASE_ANON_KEY`.
8. افتح Actions وشغّل Workflow المسمى `Build FORTEX STORE APK`.
9. بعد نجاح البناء نزّل Artifact وفك ضغطه للحصول على APK.

لا تحتاج Pydroid 3 لبناء Kotlin؛ استخدم GitHub Actions من متصفح Android أو Android Studio على كمبيوتر.

## الأمان
- لا تضع service_role أو secret key داخل APK أو GitHub.
- لا تجعل التطبيق يمنح صلاحية admin لنفسه.
- تعيين دور المدير يتم من لوحة Supabase الموثوقة فقط.
- المفتاح العام ليس بديلًا عن RLS؛ اختبر السياسات قبل الإطلاق.
- استخدم HTTPS فقط وروابط تنزيل تملك حق توزيعها.
- APK الناتج من CI نسخة Debug للتجربة، وليس إصدار Release موقعًا.
- قبل التوزيع العام أنشئ مفتاح توقيع Release واحتفظ بنسخة احتياطية آمنة خارج GitHub.
- لا يمكن تثبيت تحديث Android كتحديث فوق نسخة سابقة إلا مع applicationId وتوقيع متوافقين.

## اختبارات ما قبل الإطلاق
- الزائر يرى التطبيقات المنشورة فقط.
- الحساب غير المدير لا يستطيع الإضافة أو التعديل أو الحذف.
- المدير يستطيع إدارة التطبيقات.
- روابط HTTP لا تستخدم للتنزيل.
- اختبر انقطاع الإنترنت ورسائل الخطأ على هاتف فعلي.
- احتفظ بنسخة احتياطية دورية من قاعدة البيانات وملفات APK.

## الاستمرارية
لا توجد خدمة مجانية مضمونة إلى الأبد. حدود الخطط المجانية وسياسات السكون قد تتغير. راقب لوحة Supabase واحتفظ بنسخ احتياطية وحدّث المكتبات عند صدور إصلاحات أمنية.

## مصادر رسمية
- Android Compose: https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler
- Supabase Android: https://supabase.com/docs/guides/getting-started/quickstarts/kotlin
- Supabase RLS: https://supabase.com/docs/guides/database/postgres/row-level-security
- GitHub Actions: https://docs.github.com/actions


## توافق أدوات البناء
تم ضبط المشروع على Compose BOM `2026.12.00` مع compileSdk 37 وAGP 9.1.1/Kotlin 2.4.10. إذا عدّلت الإصدارات مستقبلًا، حدّث Gradle وAGP وKotlin وCompose معًا وفق جداول التوافق الرسمية.
