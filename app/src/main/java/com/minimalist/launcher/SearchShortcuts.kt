package com.minimalist.launcher

import java.util.Locale

enum class CustomSearchKind {
    CONTACTS_CALL,
    CONTACTS_WA,
    EXPENSE,
    YOUTUBE,
    YOUTUBE_MUSIC,
    AI
}

data class CustomSearch(
    val id: String,
    val prefix: String,
    val hintRes: Int,
    val iconRes: Int,
    val logoColor: Int,
    val kind: CustomSearchKind
) {
    val searchUrl: String?
        get() = when (kind) {
            CustomSearchKind.YOUTUBE -> "https://www.youtube.com/results?search_query={q}"
            CustomSearchKind.YOUTUBE_MUSIC -> "https://music.youtube.com/search?q={q}"
            else -> null
        }
}

object SearchShortcuts {
    val all: List<CustomSearch> = listOf(
        CustomSearch(
            "call", ".cl", R.string.search_hint_call, R.drawable.ic_contacts, 0xFF1E88E5.toInt(),
            CustomSearchKind.CONTACTS_CALL
        ),
        CustomSearch(
            "wa", ".wa", R.string.search_hint_whatsapp, R.drawable.ic_whatsapp, 0xFF25D366.toInt(),
            CustomSearchKind.CONTACTS_WA
        ),
        CustomSearch(
            "ex", ".ex", R.string.search_hint_expense, R.drawable.ic_expense, 0xFFFFB300.toInt(),
            CustomSearchKind.EXPENSE
        ),
        CustomSearch(
            "yt", ".yt", R.string.search_hint_youtube, R.drawable.ic_youtube, 0xFFFF0000.toInt(),
            CustomSearchKind.YOUTUBE
        ),
        CustomSearch(
            "ytm", ".ytm", R.string.search_hint_ytmusic, R.drawable.ic_youtube_music, 0xFFE53935.toInt(),
            CustomSearchKind.YOUTUBE_MUSIC
        ),
        CustomSearch(
            "ai", ".ai", R.string.search_hint_ai, R.drawable.ic_claude, 0x33FFFFFF.toInt(),
            CustomSearchKind.AI
        )
    )

    fun matching(query: String): List<CustomSearch> {
        if (!query.startsWith(".") || query.any { it.isWhitespace() }) return emptyList()
        val lower = query.lowercase(Locale.ROOT)
        return all.filter { it.prefix.startsWith(lower) }
    }

    fun parse(text: String): Pair<CustomSearch, String>? {
        if (!text.startsWith(".")) return null
        val space = text.indexOf(' ')
        if (space <= 1) return null
        val prefix = text.substring(0, space).lowercase(Locale.ROOT)
        val match = all.firstOrNull { it.prefix == prefix } ?: return null
        return match to text.substring(space + 1)
    }
}
