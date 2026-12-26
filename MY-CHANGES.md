<div dir="rtl">

# تعديلاتي على تلفزيونك · UrTV

إضافات سويتها لصندوق **Xiaomi TV Box (MiTV-AFKR0)**. كلها ملفات جديدة، وتطبيقات UrTV الأصلية ما تغيّرت.

## الملخّص

| # | التعديل | وش يسوي | الحالة | الملفات |
|---|---|---|---|---|
| 1 | [حارس الأزرار](#1-حارس-الأزرار) | يرجّع الأزرار وAirPlay بعد إعادة التشغيل، ويدير التشغيل والإطفاء | مركّب | [`extras/keeper`](extras/keeper) |
| 2 | [المشاهدة](#2-المشاهدة) | يفتح رابط واحد محفوظ بملء الشاشة | مركّب | [`extras/watch`](extras/watch) |
| 3 | [سكربتات الكمبيوتر](#3-سكربتات-الكمبيوتر) | تغيير الرابط وترجيع الأزرار بضغطتين | تستخدم من الكمبيوتر | [`set-link`](set-link.sh) · [`restart-remote-buttons`](restart-remote-buttons.sh) |
| 4 | [تجربة AirPlay](#4-تجربة-airplay) | يكمّل الفيديو لو اشتغل تطبيق ثاني في الجوال | تجربة، انشالت من الصندوق | [`airplay-keep-video.patch`](extras/airplay-keep-video.patch) |

## 1. حارس الأزرار

| الميزة | كيف تشتغل | الكود |
|---|---|---|
| ترجيع الأزرار وAirPlay | يفحص بعد كل إعادة تشغيل، وبعدها كل 15 دقيقة | [`Keeper.java`](extras/keeper/src/sa/mylink/keeper/Keeper.java) · [`Check.java`](extras/keeper/src/sa/mylink/keeper/Check.java) · [`Boot.java`](extras/keeper/src/sa/mylink/keeper/Boot.java) |
| التشغيل من الجوال | يبقى الصندوق متصل والتلفزيون طافي، فيشغّله تطبيق Google TV | [`Awake.java`](extras/keeper/src/sa/mylink/keeper/Awake.java) |
| الإطفاء بعد مؤقت النوم | يطفي بعد 15 دقيقة بدون تشغيل وبدون استخدام الريموت | [`Awake.java`](extras/keeper/src/sa/mylink/keeper/Awake.java) |
| إعادة تشغيل أسبوعية هادية | بين 4 و5 الفجر، والتلفزيون يبقى طافي | [`Awake.java`](extras/keeper/src/sa/mylink/keeper/Awake.java) · [`RestartNow.java`](extras/keeper/src/sa/mylink/keeper/RestartNow.java) |
| شاشة التطبيق | فحص يدوي، وزر يشغّل أو يوقف «التشغيل من الجوال» | [`Main.java`](extras/keeper/src/sa/mylink/keeper/Main.java) |

## 2. المشاهدة

| الميزة | كيف تشتغل | الكود |
|---|---|---|
| فتح الرابط | صفحة ويب بملء الشاشة، والرابط محفوظ على الصندوق وليس هنا | [`Main.java`](extras/watch/src/sa/mylink/watch/Main.java) |
| التنقل بالإطار | الأسهم تنقل إطار أزرق من رابط لرابط | [`nav.js`](extras/watch/res/raw/nav.js) |
| التنقل بالمؤشر | الأسهم تحرّك مؤشر مثل الماوس | [`Cursor.java`](extras/watch/src/sa/mylink/watch/Cursor.java) |
| القائمة | ضغطة طويلة على OK، أو زر القائمة | [`Main.java`](extras/watch/src/sa/mylink/watch/Main.java) |
| تغيير الرابط من الكمبيوتر | يستقبله من سكربت `set-link` | [`SetLink.java`](extras/watch/src/sa/mylink/watch/SetLink.java) |

## 3. سكربتات الكمبيوتر

اضغط مرتين على ملف `.bat` (المستودع لازم يكون في `C:/UrTV`):

- **[`set-link.bat`](set-link.bat):** يغيّر رابط «المشاهدة» واسمه على الشاشة.
- **[`restart-remote-buttons.bat`](restart-remote-buttons.bat):** يرجّع أزرار الريموت يدوياً.

## 4. تجربة AirPlay

تعديل على [android-airplay-server](https://github.com/jqssun/android-airplay-server) v0.0.36 (رخصة GPL-3.0). الصندوق رجع للنسخة الأصلية، والتعديل محفوظ هنا للرجوع له.

## ملفات غير موجودة هنا

مفاتيح التوقيع وملفات APK وبيانات الصندوق مستثناة عمداً، لأن المستودع عام. طريقة البناء في [`extras/README.md`](extras/README.md).

</div>
