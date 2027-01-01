package ir.karajrent.x.provider_catalog

import ir.karajrent.x.provider_catalog.Capability.*
import ir.karajrent.x.provider_catalog.SearchFamily.*

/**
 * The 10 built-in, pre-engineered providers. The user only picks by name and enters a key.
 * Every one of them gives a free / trial / monthly allowance after a normal sign-up, without a credit card
 * (reviewed 2027-01-01; providers may change their terms).
 */
object ProviderRegistry {
    val all: List<ProviderDescriptor> = listOf(
        // ---- kept from the previous catalog
        ProviderDescriptor("serper", 1, "Serper", "نتایج Google به شکل ساختاریافته",
            "۲۵۰۰ درخواست رایگان اولیه (یک‌باره)، بدون کارت", "https://serper.dev/api-keys",
            C, setOf(WEB_SEARCH, LOCAL_SEARCH, NEWS_SEARCH, USAGE_API, DATE_FILTER, SEARCH_OPERATORS), 0xFF2563EB, "Sp",
            maxResultsPerQuery = 100, creditsPerSearch = 1.0, freeCredits = 2500.0, freeCreditsMonthly = false, requestsPerMinute = 300, defaultPriority = 100),
        ProviderDescriptor("you", 2, "You.com", "جست‌وجوی وب و اخبار با Snippetهای کامل",
            "اعتبار اولیه API با ثبت‌نام، بدون کارت", "https://you.com/platform/api-keys",
            A, setOf(WEB_SEARCH, NEWS_SEARCH, DATE_FILTER), 0xFF7C3AED, "Yo",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = false, requestsPerMinute = 60, defaultPriority = 95),
        ProviderDescriptor("tavily", 3, "Tavily", "جست‌وجو، استخراج، کشف صفحات مرتبط و Crawl",
            "۱۰۰۰ اعتبار رایگان ماهانه، بدون کارت", "https://app.tavily.com/home",
            B, setOf(WEB_SEARCH, NEWS_SEARCH, EXTRACT, CRAWL, USAGE_API, DOMAIN_FILTER, DATE_FILTER), 0xFF0E9F6E, "Tv",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 100, defaultPriority = 92),
        ProviderDescriptor("firecrawl", 4, "Firecrawl", "جست‌وجوی وب، Scrape به Markdown و خزش عمیق",
            "۵۰۰ اعتبار رایگان با ثبت‌نام، بدون کارت", "https://www.firecrawl.dev/app/api-keys",
            B, setOf(WEB_SEARCH, EXTRACT, CRAWL, USAGE_API, DATE_FILTER, SEARCH_OPERATORS), 0xFFFF6A00, "Fc",
            maxResultsPerQuery = 20, creditsPerSearch = 2.0, freeCredits = 500.0, freeCreditsMonthly = false, requestsPerMinute = 10, defaultPriority = 80),
        // ---- new, no credit card
        ProviderDescriptor("serpapi", 5, "SerpApi", "نتایج زنده Google با فیلتر «ماه اخیر»",
            "۲۵۰ جست‌وجوی رایگان ماهانه، بدون کارت", "https://serpapi.com/manage-api-key",
            C, setOf(WEB_SEARCH, LOCAL_SEARCH, USAGE_API, DATE_FILTER, SEARCH_OPERATORS), 0xFF0F766E, "SA",
            maxResultsPerQuery = 100, creditsPerSearch = 1.0, freeCredits = 250.0, freeCreditsMonthly = true, requestsPerMinute = 50, defaultPriority = 90),
        ProviderDescriptor("linkup", 6, "Linkup", "جست‌وجوی هوشمند با فیلتر واقعی تاریخ انتشار",
            "اعتبار رایگانِ هر ماه شارژ می‌شود، بدون کارت (با ایمیل کاری بیشتر)", "https://app.linkup.so/api-keys",
            A, setOf(WEB_SEARCH, SEMANTIC_SEARCH, DATE_FILTER, DOMAIN_FILTER, USAGE_API), 0xFF111827, "Lk",
            maxResultsPerQuery = 20, creditsPerSearch = 0.005, freeCredits = 5.0, freeCreditsMonthly = true, requestsPerMinute = 30, defaultPriority = 88),
        ProviderDescriptor("valyu", 7, "Valyu", "جست‌وجوی وب با بازه تاریخ و تقویت منابع آگهی",
            "۱۰۰۰ اعتبار رایگان ماهانه (ایمیل کاری ۲۰۰۰)، بدون کارت", "https://platform.valyu.ai/user/account/apikeys",
            A, setOf(WEB_SEARCH, SEMANTIC_SEARCH, DATE_FILTER, DOMAIN_FILTER), 0xFF4F46E5, "Va",
            maxResultsPerQuery = 20, creditsPerSearch = 1.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 30, defaultPriority = 78),
        ProviderDescriptor("apify", 8, "Apify", "اجرای Google Search Scraper با فیلتر ۳۰ روز اخیر",
            "۵ دلار اعتبار رایگان هر ماه، بدون کارت", "https://console.apify.com/settings/integrations",
            C, setOf(WEB_SEARCH, MULTI_ENGINE_SERP, USAGE_API, DATE_FILTER, SEARCH_OPERATORS), 0xFF97D700, "Ap",
            maxResultsPerQuery = 10, creditsPerSearch = 0.004, freeCredits = 5.0, freeCreditsMonthly = true, requestsPerMinute = 10, defaultPriority = 75),
        ProviderDescriptor("searchapi", 9, "SearchApi", "نتایج Google با فیلتر زمانی",
            "۱۰۰ جست‌وجوی رایگان اولیه، بدون کارت", "https://www.searchapi.io/",
            C, setOf(WEB_SEARCH, USAGE_API, DATE_FILTER, SEARCH_OPERATORS), 0xFF0284C7, "SI",
            maxResultsPerQuery = 100, creditsPerSearch = 1.0, freeCredits = 100.0, freeCreditsMonthly = false, requestsPerMinute = 60, defaultPriority = 60),
        ProviderDescriptor("scraperapi", 10, "ScraperAPI", "خزش عمیق صفحات آگهی از پشت پروکسی (و جست‌وجوی Google)",
            "۱۰۰۰ اعتبار رایگان ماهانه، بدون کارت", "https://dashboard.scraperapi.com/",
            B, setOf(WEB_SEARCH, EXTRACT, CRAWL, USAGE_API, DATE_FILTER, SEARCH_OPERATORS), 0xFF16A34A, "SC",
            maxResultsPerQuery = 10, creditsPerSearch = 25.0, freeCredits = 1000.0, freeCreditsMonthly = true, requestsPerMinute = 20, defaultPriority = 50),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): ProviderDescriptor = byId.getValue(id)
    fun find(id: String): ProviderDescriptor? = byId[id]
    fun isKnown(id: String) = id in byId

    /** Ids of providers that existed in older versions and were removed; their stored state/keys are purged. */
    val removedIds = listOf("exa", "jina", "brave", "brightdata", "langsearch", "serphouse")

    /** Initial preferred line-up (best in the user's own benchmark): Serper · You.com · Tavily. */
    val preferredPrimary = listOf("serper", "you", "tavily")
}
