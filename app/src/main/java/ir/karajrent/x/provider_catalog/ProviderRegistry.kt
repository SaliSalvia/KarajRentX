package ir.karajrent.x.provider_catalog

import ir.karajrent.x.provider_catalog.Capability.*
import ir.karajrent.x.provider_catalog.SearchFamily.*

/** The 10 built-in, pre-engineered providers. The user only picks by name and enters a key. */
object ProviderRegistry {
    val all: List<ProviderDescriptor> = listOf(
        ProviderDescriptor("exa", 1, "Exa", "جست‌وجوی معنایی، کلیدواژه‌ای و محتوای صفحات",
            "۱۰ دلار اعتبار ماهانه + ۱۰ دلار اولیه، بدون کارت", "https://dashboard.exa.ai/api-keys",
            A, setOf(WEB_SEARCH, SEMANTIC_SEARCH, EXTRACT, DATE_FILTER, DOMAIN_FILTER), 0xFF1F40FF, "Ex",
            maxResultsPerQuery = 100, creditsPerSearch = 0.005, freeCredits = 10.0, freeCreditsMonthly = true, requestsPerMinute = 60, defaultPriority = 100),
        ProviderDescriptor("tavily", 2, "Tavily", "جست‌وجو، استخراج، کشف صفحات مرتبط و Crawl",
            "۱۰۰۰ اعتبار رایگان ماهانه، بدون کارت", "https://app.tavily.com/home",
            B, setOf(WEB_SEARCH, NEWS_SEARCH, EXTRACT, CRAWL, USAGE_API, DOMAIN_FILTER), 0xFF0E9F6E, "Tv",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 100, defaultPriority = 95),
        ProviderDescriptor("firecrawl", 3, "Firecrawl", "جست‌وجوی وب، Scrape، Markdown و Crawl چندمرحله‌ای",
            "۱۰۰۰ اعتبار رایگان ماهانه، بدون کارت", "https://www.firecrawl.dev/app/api-keys",
            B, setOf(WEB_SEARCH, EXTRACT, CRAWL, USAGE_API), 0xFFFF6A00, "Fc",
            maxResultsPerQuery = 20, creditsPerSearch = 2.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 20, defaultPriority = 80),
        ProviderDescriptor("jina", 4, "Jina AI", "جست‌وجوی وب، خواندن صفحات و PDF، استخراج Markdown",
            "۱۰ میلیون توکن اولیه؛ Reader پایه بدون کلید", "https://jina.ai/api-dashboard/",
            A, setOf(WEB_SEARCH, EXTRACT, KEYLESS_EXTRACT), 0xFF111827, "Ji",
            maxResultsPerQuery = 10, creditsPerSearch = 10000.0, freeCredits = 10_000_000.0, freeCreditsMonthly = false, requestsPerMinute = 40,
            supportsKeylessMode = true, defaultPriority = 70),
        ProviderDescriptor("you", 5, "You.com", "جست‌وجوی وب و اخبار با Snippetهای کامل",
            "اعتبار اولیه API با ثبت‌نام و تأیید حساب", "https://you.com/platform/api-keys",
            A, setOf(WEB_SEARCH, NEWS_SEARCH), 0xFF7C3AED, "Yo",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = false, requestsPerMinute = 60, defaultPriority = 60),
        ProviderDescriptor("brave", 6, "Brave Search", "موتور مستقل با ایندکس اختصاصی",
            "۵ دلار اعتبار رایگان ماهانه؛ نیاز به ثبت کارت", "https://api-dashboard.search.brave.com/app/keys",
            A, setOf(WEB_SEARCH, NEWS_SEARCH, DATE_FILTER), 0xFFFB542B, "Br",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 60, defaultPriority = 65),
        ProviderDescriptor("brightdata", 7, "Bright Data", "نتایج Google، Bing، Yandex و DuckDuckGo",
            "۵۰۰۰ رکورد رایگان ماهانه، بدون کارت", "https://brightdata.com/cp/setting/users",
            C, setOf(WEB_SEARCH, MULTI_ENGINE_SERP, LOCAL_SEARCH), 0xFF3D7FFC, "BD",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 5000.0, freeCreditsMonthly = true, requestsPerMinute = 60, defaultPriority = 55),
        ProviderDescriptor("serper", 8, "Serper", "نتایج Google به شکل ساختاریافته",
            "۲۵۰۰ درخواست رایگان اولیه (یک‌باره)", "https://serper.dev/api-keys",
            C, setOf(WEB_SEARCH, LOCAL_SEARCH, NEWS_SEARCH, USAGE_API), 0xFF2563EB, "Sp",
            maxResultsPerQuery = 100, creditsPerSearch = 1.0, freeCredits = 2500.0, freeCreditsMonthly = false, requestsPerMinute = 300, defaultPriority = 75),
        ProviderDescriptor("langsearch", 9, "LangSearch", "جست‌وجو با متن کامل صفحات و فیلتر تاریخ",
            "پلن رایگان با سهمیه توکن روزانه", "https://langsearch.com/api-keys",
            A, setOf(WEB_SEARCH, SEMANTIC_SEARCH, DATE_FILTER), 0xFF0891B2, "LS",
            maxResultsPerQuery = 10, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 60, defaultPriority = 58),
        ProviderDescriptor("serphouse", 10, "SERPHouse", "نتایج Google، Bing و Yahoo؛ منطقه‌ای و محلی",
            "۴۰۰۰ اعتبار رایگان ماهانه، بدون کارت", "https://app.serphouse.com/api-token",
            C, setOf(WEB_SEARCH, MULTI_ENGINE_SERP, LOCAL_SEARCH, NEWS_SEARCH, USAGE_API), 0xFFDC2626, "SH",
            maxResultsPerQuery = 100, creditsPerSearch = 1.0, freeCredits = 4000.0, freeCreditsMonthly = true, requestsPerMinute = 60, defaultPriority = 90),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): ProviderDescriptor = byId.getValue(id)
    fun find(id: String): ProviderDescriptor? = byId[id]

    /** Initial preferred line-up when connected: Engine 1 Exa, Engine 2 Tavily, Engine 3 SERPHouse. */
    val preferredPrimary = listOf("exa", "tavily", "serphouse")
}
