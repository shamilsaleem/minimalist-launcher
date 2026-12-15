package com.minimalist.launcher

/** Built-in search engines. The {q} placeholder is replaced with a URL encoded query. */
data class SearchEngine(val id: String, val name: String, val url: String)

/** Built-in AI providers. `home` is used when the query is empty. */
data class AiProvider(val id: String, val name: String, val url: String, val home: String, val iconRes: Int)

object Providers {

    val searchEngines: List<SearchEngine> = listOf(
        SearchEngine("google", "Google", "https://www.google.com/search?q={q}"),
        SearchEngine("bing", "Bing", "https://www.bing.com/search?q={q}"),
        SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q={q}"),
        SearchEngine("brave", "Brave", "https://search.brave.com/search?q={q}"),
        SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q={q}"),
        SearchEngine("startpage", "Startpage", "https://www.startpage.com/sp/search?query={q}")
    )

    val aiProviders: List<AiProvider> = listOf(
        AiProvider("claude", "Claude", "https://claude.ai/new?q={q}", "https://claude.ai/new", R.drawable.ic_claude),
        AiProvider("chatgpt", "ChatGPT", "https://chatgpt.com/?q={q}", "https://chatgpt.com/", R.drawable.ic_chatgpt),
        AiProvider("gemini", "Gemini", "https://gemini.google.com/app?q={q}", "https://gemini.google.com/app", R.drawable.ic_gemini),
        AiProvider("perplexity", "Perplexity", "https://www.perplexity.ai/search?q={q}", "https://www.perplexity.ai/", R.drawable.ic_perplexity),
        AiProvider("grok", "Grok", "https://grok.com/?q={q}", "https://grok.com/", R.drawable.ic_grok),
        AiProvider("deepseek", "DeepSeek", "https://chat.deepseek.com/?q={q}", "https://chat.deepseek.com/", R.drawable.ic_deepseek),
        AiProvider("copilot", "Copilot", "https://copilot.microsoft.com/?q={q}", "https://copilot.microsoft.com/", R.drawable.ic_copilot)
    )

    fun searchEngine(id: String): SearchEngine =
        searchEngines.firstOrNull { it.id == id } ?: searchEngines.first()

    fun aiProvider(id: String): AiProvider =
        aiProviders.firstOrNull { it.id == id } ?: aiProviders.first()
}
