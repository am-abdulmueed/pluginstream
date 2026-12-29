package com.betapix.pluginstream.ui.games

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The shape of the bundled `psgames.json`: a header plus the game list. */
@Serializable
private data class GamesFile(
    val title: String = "",
    val total_count: Int = 0,
    val hits: List<Game> = emptyList(),
)

/**
 * The games catalog, read straight from the app's own assets.
 *
 * The list ships inside the APK (`assets/psgames.json`) and is never fetched:
 * no CDN, no GitHub, no network at all. The playable pages themselves load
 * online in the player webview, but the browse list works offline.
 */
object GamesCatalog {
    private const val ASSET_NAME = "psgames.json"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Parses the shipped list, dropping entries that have no playable URL. The
     * list is also deduped on the play URL, which is the grid's key: a repeated
     * URL would otherwise make two rows share a key and crash the grid.
     */
    fun load(context: Context): List<Game> = try {
        val raw = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
        // The file starts with a UTF-8 BOM; the parser rejects it, so it is stripped.
        val text = raw.removePrefix("\uFEFF")
        json.decodeFromString<GamesFile>(text)
            .hits
            .filter { it.playUrl.isNotBlank() }
            .distinctBy { it.key }
    } catch (e: Exception) {
        emptyList()
    }
}
