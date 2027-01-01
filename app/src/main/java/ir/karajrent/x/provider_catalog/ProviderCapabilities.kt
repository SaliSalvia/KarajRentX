package ir.karajrent.x.provider_catalog

/** What a provider can actually do. Used to pick fallbacks by needed capability, not by insertion order. */
enum class Capability { WEB_SEARCH, SEMANTIC_SEARCH, NEWS_SEARCH, LOCAL_SEARCH, MULTI_ENGINE_SERP, EXTRACT, CRAWL, KEYLESS_EXTRACT, USAGE_API, DATE_FILTER, DOMAIN_FILTER,
    /** Google-style operators (-word, site:) are honoured, so sale/exchange ads can be excluded in the query itself. */
    SEARCH_OPERATORS }

/** Three search families. The orchestrator tries to keep one engine of each family active for diversity. */
enum class SearchFamily(val titleFa: String, val descriptionFa: String) {
    A("جست‌وجوی عمومی و معنایی", "کشف معنایی، جست‌وجوی گسترده و منابع متنوع"),
    B("جست‌وجوی هوشمند و استخراج", "جست‌وجو، استخراج و بررسی عمیق‌تر صفحات"),
    C("SERP و چندموتوره", "نتایج موتورهای جست‌وجوی عمومی و منطقه‌ای"),
}
