# KarajRent X

**Advanced On-Device Real Estate Discovery Engine** — اپلیکیشن بومی اندروید (Kotlin + Jetpack Compose) برای استخراج حداکثری آگهی‌های به‌روز اجاره و رهن کرج از همه سایت‌ها.

معماری: **Pre-integrated Provider Catalog + Triple Search Orchestrator + Adaptive Failover + On-device Intelligence**

## برای کاربر
۱. یکی از ۱۰ ارائه‌دهنده را با نام و لوگو انتخاب کنید.
۲. فقط کلید API را وارد کنید (لینک رسمی دریافت کلید داخل برنامه است).
۳. «تست اتصال و افزودن» — اگر کلید کار کند، رمزگذاری و ذخیره می‌شود.
هیچ فیلدی برای آدرس API، Endpoint، Header یا پارامتر وجود ندارد.

## ارائه‌دهندگان داخلی
| # | سرویس | خانواده | قابلیت‌ها |
|---|---|---|---|
| 01 | Exa | A | جست‌وجوی معنایی، محتوای صفحه، Extract |
| 02 | Tavily | B | جست‌وجو، Extract، Usage رسمی |
| 03 | Firecrawl | B | جست‌وجو، Scrape به Markdown، Usage رسمی |
| 04 | Jina AI | A | جست‌وجو، Reader (حالت بدون کلید) |
| 05 | You.com | A | وب و اخبار |
| 06 | Brave Search | A | ایندکس مستقل |
| 07 | Bright Data | C | Google/Bing/Yandex/DuckDuckGo — Zone خودکار کشف می‌شود |
| 08 | Serper | C | Google SERP + Places |
| 09 | LangSearch | A | متن کامل، فیلتر تاریخ |
| 10 | SERPHouse | C | Google/Bing منطقه‌ای، Usage رسمی |

## سازوکار
- **Triple Engine Controller**: حداکثر ۳ موتور هم‌زمان، تا جای ممکن یکی از هر خانواده (A/B/C). ترجیح اولیه Exa · Tavily · SERPHouse؛ بعد از آن امتیاز واقعی تصمیم می‌گیرد.
- **امتیازدهی** (`ProviderScorer`): آگهی جدید یکتا ۳۰٪، ارتباط با بازار کرج ۲۵٪، کامل‌بودن ۱۵٪، تنوع منبع ۱۵٪، سرعت و پایداری ۱۰٪، بازده اعتبار ۵٪.
- **Failover**: خطای کلید → خروج از چرخه؛ اتمام اعتبار → غیرفعال تا دوره بعد؛ خطای موقت → Backoff نمایی و Circuit Breaker. جایگزین بر اساس قابلیت و خانواده انتخاب می‌شود، نه ترتیب افزودن. نتیجه خالی خرابی حساب نمی‌شود.
- **Query Sharding**: ۸۵٪ جست‌وجوی اختصاصی (هر موتور یک زاویه: عمومی/مالک، شرایط مالی، محله‌ها و منابع تازه) + ۱۵٪ جست‌وجوی کنترل مشترک برای مقایسه.
- **خزش محلی**: OkHttp + Jsoup، WebView برای صفحات JavaScript، احترام به robots.txt، کشف sitemap و صفحات بعدی، و Extract سرویس‌ها وقتی صفحه مستقیم باز نشود.
- **استخراج فارسی**: ودیعه، اجاره ماهانه، رهن کامل، قابلیت تبدیل، وثیقه و ضمانت به‌صورت فیلدهای جدا؛ متراژ، خواب، طبقه، سال ساخت، پارکینگ، آسانسور، انباری، تراس، گرمایش، سرمایش، بازسازی. آنچه آگهی نگفته `UNKNOWN` است، نه `NO`.
- **Deduplication سه‌سطحی**: قطعی (ادغام خودکار)، محتمل (برای بررسی کاربر)، مستقل. دو واحد هم‌قیمت در یک ساختمان خودکار ادغام نمی‌شوند. همه لینک‌های اصلی حفظ می‌شوند. نشانه‌ها: Canonical URL، شناسه آگهی، شباهت متن، ویژگی‌ها، dHash تصویر.
- **Benchmark**: ۷ جست‌وجوی ثابت کرج روی هر سرویس؛ نتیجه در انتخاب موتورها لحاظ می‌شود.
- **سهمیه**: Usage رسمی در صورت وجود، وگرنه تخمین با برچسب «تخمینی». سقف ماهانه انتخابی کاربر هرگز رد نمی‌شود. هیچ مسیر خرید یا شارژ خودکار وجود ندارد.
- **امنیت**: Android Keystore + AES-256-GCM، کلیدها نه در APK، نه در لاگ، نه در پشتیبان. FLAG_SECURE روی صفحه کلید. پشتیبان با رمز (PBKDF2 + AES-GCM). `allowBackup=false`.
- **ماندگاری**: Room + WAL؛ نتایج خام، صف خزش، تاریخچه قیمت و اسکن‌های نیمه‌تمام تراکنشی ذخیره می‌شوند و بعد از بسته‌شدن برنامه ادامه می‌یابند.
- **بک‌اند: صفر.** همه‌چیز روی گوشی. اینترنت مستقیم یا از مسیر VPN سیستم.

## ساختار کد
```
app/src/main/java/ir/karajrent/x/
├── provider_catalog/   ProviderRegistry, ProviderDescriptor, ProviderCapabilities, ProviderCatalogVersion
├── providers/          core/ + exa, tavily, firecrawl, jina, you, brave, brightdata, serper, langsearch, serphouse
├── orchestration/      TripleEngineCoordinator, PrimaryPoolManager, FallbackManager, ProviderHealthManager, ProviderScorer, CircuitBreaker, QuotaManager
├── discovery/          QueryPlanner, QueryExpansionEngine, QueryShardAllocator, DistrictDictionary, SourceDiscovery
├── crawler/            HttpCrawler, JsoupCrawler, WebViewCrawler, SitemapDiscovery, CrawlQueue
├── intelligence/       PersianNormalizer, PersianNumberParser, RentParser, PropertyFeatureParser, DuplicateResolver, PropertyFingerprint, ImageHasher, SearchBenchmark
├── data/               database, entities, repositories, migrations
├── security/           ApiVault, KeystoreManager, BackupManager, PrivacyManager
├── network/            NetworkMonitor, VpnDetector, ConnectionDiagnostics
├── settings/, work/    تنظیمات و اسکن پس‌زمینه (WorkManager)
└── ui/                 onboarding, provider_catalog, api_manager, dashboard, listings, filters, benchmark, settings
```

## ساخت
نیازمندی: JDK 17 و Android SDK 34.
```bash
./gradlew :app:testDebugUnitTest      # تست پارسرها، Dedup و Sharding
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
```
هر Push به `main` در GitHub Actions تست‌ها را اجرا و APK را در بخش Artifacts قرار می‌دهد. نسخه release با کلید debug امضا می‌شود تا نصب‌پذیر باشد؛ برای Google Play کلید امضای خودتان را در `app/build.gradle.kts` تنظیم کنید.

## محدودیت‌ها
- ایندکس هیچ Search APIای کامل نیست؛ سایت‌های خصوصی، صفحات محافظت‌شده و آگهی‌های ایندکس‌نشده تضمین نمی‌شوند. خزش فقط روی صفحات عمومی و با رعایت robots.txt انجام می‌شود.
- Endpointها و شرایط رایگان بر اساس مستندات در ۱ ژانویه ۲۰۲۷ نوشته شده‌اند و ممکن است تغییر کنند؛ در آن صورت فقط Adapter همان سرویس نیاز به اصلاح دارد.
- رمزگذاری، کلید را در زمان استفاده از ابزارهای پیشرفته روی دستگاهِ روت‌شده کاملاً مصون نمی‌کند. هر کاربر باید کلید شخصی خودش را وارد کند.
- صفحه نقشه هنوز پیاده نشده است.
