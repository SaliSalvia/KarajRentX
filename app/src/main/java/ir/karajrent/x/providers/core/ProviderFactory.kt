package ir.karajrent.x.providers.core

import ir.karajrent.x.providers.brave.BraveProvider
import ir.karajrent.x.providers.brightdata.BrightDataProvider
import ir.karajrent.x.providers.exa.ExaProvider
import ir.karajrent.x.providers.firecrawl.FirecrawlProvider
import ir.karajrent.x.providers.jina.JinaProvider
import ir.karajrent.x.providers.langsearch.LangSearchProvider
import ir.karajrent.x.providers.serper.SerperProvider
import ir.karajrent.x.providers.serphouse.SerpHouseProvider
import ir.karajrent.x.providers.tavily.TavilyProvider
import ir.karajrent.x.providers.you.YouProvider

object ProviderFactory {
    fun create(id: String, apiKey: String): SearchProvider = when (id) {
        "exa" -> ExaProvider(apiKey)
        "tavily" -> TavilyProvider(apiKey)
        "firecrawl" -> FirecrawlProvider(apiKey)
        "jina" -> JinaProvider(apiKey)
        "you" -> YouProvider(apiKey)
        "brave" -> BraveProvider(apiKey)
        "brightdata" -> BrightDataProvider(apiKey)
        "serper" -> SerperProvider(apiKey)
        "langsearch" -> LangSearchProvider(apiKey)
        "serphouse" -> SerpHouseProvider(apiKey)
        else -> error("Unknown provider $id")
    }
}
