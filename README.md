# SMS PDF Backup

اپلیکیشن اندرویدی تمام‌فارسی (RTL) برای بایگانی پیامک‌ها و تاریخچه تماس‌ها و تبدیل آن‌ها به فایل‌های PDF خوانا و قابل چاپ، با پشتیبانی کامل از تقویم شمسی و فونت وزیرمتن.

## امکانات

- **ورود سوابق**
  - فایل‌های پشتیبان با فرمت XML، CSV، JSON و TXT
  - دریافت از طریق Share Sheet اندروید
  - ثبت دستی پیامک یا تماس با انتخاب مخاطب و تاریخ شمسی

- **فیلتر و جستجو**
  - بازه زمانی با تقویم شمسی (امروز، ۷ روز اخیر، ۳۰ روز اخیر، این ماه)
  - فیلتر بر اساس نوع (پیامک / تماس)
  - جستجو در نام مخاطب، شماره و متن پیام

- **خروجی PDF**
  - PDF یکجا از تمام سوابق انتخاب‌شده
  - PDF جداگانه برای هر چت/مخاطب
  - نام‌گذاری خودکار فایل‌ها
  - پیش‌نمایش داخلی، اشتراک‌گذاری و ذخیره در `Downloads/SMS_PDF_Backup`

- **۱۰۰٪ آفلاین**
  - تمام داده‌ها فقط روی دستگاه پردازش و ذخیره می‌شوند
  - هیچ اطلاعاتی به اینترنت ارسال نمی‌شود

## حریم خصوصی

این نسخه هیچ دسترسی به `READ_SMS` یا `READ_CALL_LOG` درخواست نمی‌کند.  
تنها دسترسی اختیاری `READ_CONTACTS` است که فقط برای تطبیق نام مخاطبین استفاده می‌شود.

## ساخت APK

### با GitHub Actions
پس از push به مخزن، workflow به‌صورت خودکار APK را می‌سازد.  
از تب **Actions** فایل را از بخش Artifacts دانلود کنید.

### با Android Studio / Gradle

```bash
base64 -d debug.keystore.base64 > debug.keystore
cp .env.example .env
./gradlew assembleDebug
```

خروجی:
```
app/build/outputs/apk/debug/app-debug.apk
```

## ساختار پروژه

```text
app/src/main/java/com/example/
├── MainActivity.kt
├── data/
│   ├── contacts/
│   ├── filter/
│   ├── local/
│   ├── model/
│   ├── parser/
│   └── pdf/
├── ui/
│   ├── components/
│   ├── screens/
│   └── theme/
└── util/JalaliCalendar.kt
```
