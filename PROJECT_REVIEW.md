# NetPulse — بررسی و رفع مشکلات

**تاریخ:** ۲۰۲۶-۰۸-۲۲ — **وضعیت: تمام موارد فهرستشده در بررسی اولیه رفع شد**

> ⚠️ این محیط سندباکس دسترسی اینترنت برای دانلود JDK/Gradle ندارد، بنابراین بیلد واقعی در اینجا اجرا نشد. برای تأیید نهایی روی سیستم خودتان: `build.bat` (ویندوز) یا `gradlew.bat assembleDebug` اجرا کنید. `build.bat` بهصورت خودکار JDK را بررسی، SDK، Gradle 9.1 و Wrapper را بوتاسترپ میکند.

---

## ✅ رفع موارد بلاککننده (بیلد)

| مورد | راهحل |
|---|---|
| نبود Gradle Wrapper | `gradle/wrapper/gradle-wrapper.properties` اضافه شد؛ `build.bat` در اولین اجرا Gradle 9.1.0 را دانلود و `gradlew.bat` + jar را تولید میکند. |
| keystore دیباگ سفارشیِ ناقص | کانفیگ دستی `debugConfig` حذف شد؛ دیباگ از keystore استاندارد خودکار AGP (`~/.android/debug.keystore`) استفاده میکند. |
| امضای Release ناقص | حالا از `keystore.properties` (git-ignored) خوانده میشود؛ `build.bat` در بیلد release فایل `my-upload-key.jks` را میسازد. بدون keystore هم APK منتشرنشده (unsigned) ساخته میشود. |
| `android.useAndroidX` نبود (بلوکر واقعی) | به `gradle.properties` اضافه شد. |
| نسخهٔ test/debug Compose | `platform(BOM)` به config های `testImplementation`/`debugImplementation` اضافه شد (وگرنه `ui-test-junit4` و `ui-test-manifest` بدون نسخه resolve نمیشدند). |
| تست Instrumentation باطل | assert به `com.aistudio.netpulse.kpvrx` اصلاح شد. |
| مستندات بیلد | `README.md` + `build.bat` اضافه شد. |

## ✅ رفع باگهای منطقی

- **تکثیر تارگتهای پیشفرض:** `seedDefaultPingTargetsIfEmpty` حالا واقعاً جدول خالی را چک میکند و فقط یکبار seed میکند.
- **Android 15 / FGS:** نوع سرویسهای مانیتور و HUD از `dataSync` به `specialUse` (با `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` و مجوز `FOREGROUND_SERVICE_SPECIAL_USE`) تغییر کرد → محدودیت ۶ ساعته و ممنوعیت `BOOT_COMPLETED` رفع شد؛ `onStartCommand` دیگر بعد از خاموش بودن مانیتور، سرویس را با `START_STICKY` زنده نمیکند.
- **«خاموش کردن پایش» بیاثر:** حلقهٔ سمپلینگ حالا `backgroundMonitoringEnabled` را هر دور چک میکند و هنگام فعال شدن دوباره restarted میشود.
- **مصرف دیتا:** پایش دورهای **فقط پینگ** است (بدون دانلود). سرعت واقعی کوچک (۶۴KB) هر ۳۰ دور (~۳۰ دقیقه، با حالت کممصرف ~۹۰ دقیقه) اندازهگیری و آخرین مقدار واقعی روی داشبورد/ویجت نمایش داده میشود. پیشفرض بازهٔ نمونهبرداری از ۱۵ به ۶۰ ثانیه تغییر کرد و `lowPowerAdaptive` حالا بازه را ×۳ میکند.
- **اعداد جعلی:** بقعهٔ ۱۸.۵/۹.۲ Mbps، تخمین `download×0.35`، `download×0.4` و دیتای جعلی Wi-Fi (`-65 dBm / 5 GHz`) حذف شد؛ در خطا مقدار `0.0` (صادقانه) برمیگردد.
- **کیفیت غیرواقعی:** `calculateQuality` حالا سرعت و پکتلاس واقعی را میگیرد و وقتی سرعت ناشناخته است هرگز «Excellent» نمیگوید.
- **DNS واقعی:** بنچمارک DNS حالا کوئری UDP واقعی `one.one.one.one` میزند (با Transaction ID و RCODE) بهجای TCP-connect به پورت ۵۳.
- **ستونهای خالی CSV:** `packetLossPercent` و `ipAddress` در رکوردها ذخیره میشوند.
- **پاک شدن دیتابیس:** `fallbackToDestructiveMigration()` حذف و `MIGRATION_1_2` (CREATE TABLE + ALTER) اضافه شد.
- **SSID وایفای:** مجوزهای `ACCESS_FINE/COARSE_LOCATION` به مانیفست و درخواست runtime (LaunchedEffect در MainScreen) اضافه شد؛ `-127 dBm` و فرکانس نامعتبر دیگر نمایش داده نمیشوند.
- **HUD Overlay:** حالا سرویس Foreground (`specialUse`) است و با پسزمینه شدن از بین نمیرود؛ موقعیت draggable به محدودهٔ صفحه clamp میشود؛ بدون مجوز، تنظیم روشن نمیشود.

## ✅ ویژگیهای مرده فعال شدند

- **هشدار پکتلاس** در `AlertsEngine` با cooldown پنجدقیقهای و رشتهٔ جدید `notif_alert_packet_loss_*`.
- **هشدار سقف دیتا** هنگام عبور از ۸۰٪/۹۵٪/۱۰۰٪ با dedupe در هر سیکل صورتحساب، از `loadDataUsageInfo` صدا زده میشود.
- **گزارش روزانه** با `DailySummaryScheduler` (AlarmManager یکبار در روز، ریآرم بعد از بوت/آپدیت) و `DailySummaryReceiver` پیاده شد.
- **`lowPowerAdaptive`** (بازهٔ ×۳) و **`notificationDetailed`** (ساده/تفصیلی) اثر واقعی گرفتند؛ toggle «اعلان تفصیلی» به Settings اضافه شد.
- **خروجی CSV واقعی** با FileProvider (`shareExportFile`) و escape مطابق RFC 4180 جایگزین اشتراک متن ساده شد.

## ✅ اصلاحات UX/دقت داده

- گزارشها دیگر **عدد جعلی** تولید نمیکنند (صفرهای واقعی + پیام «داده کافی نیست»).
- سقف دیتای اعشاری (مثلاً ۵۰.۵ GB) درست فرمت میشود؛ کوئری بلااستفادهٔ Wi-Fi حذف شد.
- LAN Scanner با کلید عددی IP مرتب میشود (باگ `.100` قبل از `.20` رفع شد).
- لرزش وابسته به رشتهٔ `unit_ms_float` حذف شد؛ پینگ با `formatPing` نمایش داده میشود.
- متنهای هاردکد انگلیسی در `PermissionBanner` و `InteractiveChart` به منابع `en`/`fa` منتقل شدند.
- نوار پیشرفت تست کامل حالا روی ۱۰۰٪ میماند.

## ✅ تمیزسازی وابستگیها / بیلد

- حذف وابستگیهای بلااستفاده: Firebase (BOM/AI/AppCheck/Rules) + پلاگین google-services، Retrofit، converter-moshi، moshi، logging-interceptor، datastore، camera، accompanist، play-services-location، coil، navigation، credentials/googleid و پلاگین secrets.
- `isMinifyEnabled`/`isShrinkResources` برای release فعال شد؛ `proguard-rules.pro` برای Room/OkHttp/Coroutines تکمیل شد.
- `metadata.json` (ادعای Gemini) بهروزرسانی شد.

## ✅ تستها

- `ExampleInstrumentedTest` اصلاح شد.
- تستهای واحد واقعی جدید: `QualitySamplerTest` (طبقهبندی کیفیت با سرعت/پکتلاس)، `NumberFormatterHelperTest` (ارقام فارسی)، `JalaliCalendarHelperTest` (تاریخ جلالی).

---

## 📁 فایلهای جدید

- `build.bat` — بیلد یککلیکی ویندوز (debug/release/test)
- `README.md` — مستندات بیلد
- `app/src/main/java/com/example/receiver/DailySummaryScheduler.kt` + `DailySummaryReceiver.kt`
- `app/src/main/res/xml/file_paths.xml` (FileProvider)
- تستهای واحد جدید

**پیشنهاد بعدی:** اجرای `build.bat assembleDebug` روی سیستم خودتان و در صورت خطا، لاگ را ارسال کنید تا همان لحظه رفع شود.
