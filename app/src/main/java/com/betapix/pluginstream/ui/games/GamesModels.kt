package com.betapix.pluginstream.ui.games

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * One game in the bundled catalog. Every field has a default so a leaner JSON
 * entry (the shipped file only carries title/url/genres/images) still decodes.
 *
 * [images] stays a raw [JsonElement]: the playgama export writes it as an
 * object `{ icon, poster }` today, but older/other exports used a string or a
 * list, so it is read defensively instead of pinned to one shape.
 */
@Serializable
data class Game(
    val title: String = "",
    val gameURL: String = "",
    val playgamaGameUrl: String? = null,
    val description: String? = null,
    val howToPlayText: String? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val embed: String? = null,
    val isFeatured: Boolean = false,
    val images: JsonElement? = null,
) {
    /** The best icon available: the dedicated icon, else the poster. */
    val iconUrl: String?
        get() = imageUrl("icon") ?: imageUrl("poster")

    /** The best wide artwork available: the poster, else the icon. */
    val posterUrl: String?
        get() = imageUrl("poster") ?: imageUrl("icon")

    /** The stable identity a saved game is stored under. */
    val key: String
        get() = playUrl.ifBlank { title }

    /**
     * What the webview should open: the primary URL, then the playgama mirror,
     * then the `src` of a raw iframe/embed block.
     */
    val playUrl: String
        get() {
            if (gameURL.isNotBlank()) return gameURL
            if (!playgamaGameUrl.isNullOrBlank()) return playgamaGameUrl
            val raw = embed ?: return ""
            val match = IFRAME_SRC.find(raw)
            return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: raw
        }

    private fun imageUrl(key: String): String? {
        val obj = images as? JsonObject ?: return null
        val value = obj[key] as? JsonPrimitive ?: return null
        return value.content.takeIf { it.isNotBlank() }
    }

    private companion object {
        val IFRAME_SRC = Regex("""src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    }
}

/**
 * Narrows the catalog for the browse screen. Pure on purpose: it is the only
 * logic the games grid has, so it is unit-tested without a Context.
 *
 * [savedOnly] keeps the saved shelf (keys in [savedKeys]); [genre] keeps games
 * carrying that tag; [query] matches the title or any genre, case-insensitively.
 */
fun filterGames(
    games: List<Game>,
    query: String,
    savedKeys: Set<String> = emptySet(),
    savedOnly: Boolean = false,
    genre: String? = null,
): List<Game> {
    val q = query.trim().lowercase()
    return games.filter { game ->
        if (savedOnly && game.key !in savedKeys) return@filter false
        if (genre != null && game.genres.none { it.trim().equals(genre, ignoreCase = true) }) {
            return@filter false
        }
        if (q.isEmpty()) return@filter true
        game.title.lowercase().contains(q) || game.genres.any { it.lowercase().contains(q) }
    }
}

/**
 * The most common genres in [games], most frequent first and capped at [limit].
 * Tie-broken alphabetically so the chip row is stable between loads. Pure, so
 * the genre shelf is unit-tested without a Context.
 */
fun topGenres(games: List<Game>, limit: Int): List<String> = games
    .asSequence()
    .flatMap { it.genres.asSequence() }
    .map { it.trim().lowercase() }
    .filter { it.isNotEmpty() }
    .groupingBy { it }
    .eachCount()
    .entries
    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    .take(limit)
    .map { it.key }
    .toList()

/** The stored slug shown as a label: "first-person-shooter" -> "First Person Shooter". */
fun genreLabel(raw: String): String = raw
    .split('-', '_', ' ')
    .filter { it.isNotEmpty() }
    .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
