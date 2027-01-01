package ir.karajrent.x.providers.core

import ir.karajrent.x.providers.apify.ApifyProvider
import ir.karajrent.x.providers.firecrawl.FirecrawlProvider
import ir.karajrent.x.providers.linkup.LinkupProvider
import ir.karajrent.x.providers.scraperapi.ScraperApiProvider
import ir.karajrent.x.providers.searchapi.SearchApiProvider
import ir.karajrent.x.providers.serpapi.SerpApiProvider
import ir.karajrent.x.providers.serper.SerperProvider
import ir.karajrent.x.providers.tavily.TavilyProvider
import ir.karajrent.x.providers.valyu.ValyuProvider
import ir.karajrent.x.providers.you.YouProvider

object ProviderFactory {
    fun create(id: String, apiKey: String): SearchProvider = when (id) {
        "serper" -> SerperProvider(apiKey)
        "you" -> YouProvider(apiKey)
        "tavily" -> TavilyProvider(apiKey)
        "firecrawl" -> FirecrawlProvider(apiKey)
        "serpapi" -> SerpApiProvider(apiKey)
        "linkup" -> LinkupProvider(apiKey)
        "valyu" -> ValyuProvider(apiKey)
        "apify" -> ApifyProvider(apiKey)
        "searchapi" -> SearchApiProvider(apiKey)
        "scraperapi" -> ScraperApiProvider(apiKey)
        else -> error("Unknown provider $id")
    }
}
