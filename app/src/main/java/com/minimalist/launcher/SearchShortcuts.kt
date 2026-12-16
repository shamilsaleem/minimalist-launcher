package com.minimalist.launcher

import java.util.Locale

enum class CustomSearchKind {
    CONTACTS_CALL,
    CONTACTS_WA,
    YOUTUBE,
    YOUTUBE_MUSIC,
    AI
}

data class CustomSearch(
    val id: String,
    val prefix: String,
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
            "call", ".call", R.drawable.ic_contacts, 0xFF1E88E5.toInt(),
            CustomSearchKind.CONTACTS_CALL
        ),
        CustomSearch(
            "wa", ".wa", R.drawable.ic_whatsapp, 0xFF25D366.toInt(),
            CustomSearchKind.CONTACTS_WA
        ),
        CustomSearch(
            "yt", ".yt", R.drawable.ic_youtube, 0xFFFF0000.toInt(),
            CustomSearchKind.YOUTUBE
        ),
        CustomSearch(
            "ytm", ".ytm", R.drawable.ic_youtube_music, 0xFFE53935.toInt(),
            CustomSearchKind.YOUTUBE_MUSIC
        ),
        CustomSearch(
            "ai", ".ai", R.drawable.ic_claude, 0x33FFFFFF.toInt(),
            CustomSearchKind.AI
        )
    )

    fun parse(text: String): Pair<CustomSearch, String>? {
        if (!text.startsWith(".")) return null
        val space = text.indexOf(' ')
        if (space <= 1) return null
        val prefix = text.substring(0, space).lowercase(Locale.ROOT)
        val match = all.firstOrNull { it.prefix == prefix } ?: return null
        return match to text.substring(space + 1)
    }
}
