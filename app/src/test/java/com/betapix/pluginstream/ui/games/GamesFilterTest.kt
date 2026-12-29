package com.betapix.pluginstream.ui.games

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The games grid's only logic is [filterGames]; these pin its behaviour so a
 * change to the search or the saved shelf cannot slip through unnoticed.
 */
class GamesFilterTest {

    private val games = listOf(
        Game(
            title = "Space Shooter",
            gameURL = "https://playgama.com/export/game/space",
            genres = listOf("Arcade", "Action"),
        ),
        Game(
            title = "Puzzle Master",
            gameURL = "https://playgama.com/export/game/puzzle",
            genres = listOf("Puzzle"),
        ),
        Game(
            title = "Racing Kings",
            gameURL = "https://playgama.com/export/game/racing",
            genres = listOf("Racing", "Sports"),
        ),
    )

    @Test
    fun emptyQueryKeepsEveryGame() {
        assertEquals(games, filterGames(games, ""))
    }

    @Test
    fun queryMatchesTitleIgnoringCase() {
        assertEquals(
            listOf("Puzzle Master"),
            filterGames(games, "puzZle").map { it.title },
        )
    }

    @Test
    fun queryMatchesGenre() {
        assertEquals(
            listOf("Racing Kings"),
            filterGames(games, "sports").map { it.title },
        )
    }

    @Test
    fun savedOnlyKeepsSavedKeys() {
        val saved = setOf(games[0].key)
        assertEquals(
            listOf("Space Shooter"),
            filterGames(games, "", saved, savedOnly = true).map { it.title },
        )
    }

    @Test
    fun savedOnlyCombinesWithQuery() {
        val saved = games.map { it.key }.toSet()
        assertEquals(
            listOf("Puzzle Master"),
            filterGames(games, "puzzle", saved, savedOnly = true).map { it.title },
        )
    }

    @Test
    fun keyFallsBackToTitleWhenUrlBlank() {
        assertEquals("Only Title", Game(title = "Only Title").key)
    }

    @Test
    fun playUrlPrefersEmbedIframeSource() {
        val game = Game(embed = "<iframe src=\"https://games.example/xyz\"></iframe>")
        assertEquals("https://games.example/xyz", game.playUrl)
    }

    @Test
    fun genreKeepsMatchingGamesIgnoringCase() {
        assertEquals(
            listOf("Space Shooter"),
            filterGames(games, "", genre = "action").map { it.title },
        )
    }

    @Test
    fun genreCombinesWithQuery() {
        assertEquals(
            listOf("Racing Kings"),
            filterGames(games, "racing", genre = "sports").map { it.title },
        )
    }

    @Test
    fun topGenresRanksFrequentFirst() {
        val catalog = listOf(
            Game(title = "A", genres = listOf("Action", "Puzzle")),
            Game(title = "B", genres = listOf("Action", "Racing")),
            Game(title = "C", genres = listOf("Puzzle")),
        )
        assertEquals(listOf("action", "puzzle", "racing"), topGenres(catalog, limit = 3))
    }

    @Test
    fun topGenresNormalisesCaseAndTrims() {
        val catalog = listOf(
            Game(title = "A", genres = listOf("Action")),
            Game(title = "B", genres = listOf(" action ", "Puzzle")),
        )
        assertEquals(listOf("action", "puzzle"), topGenres(catalog, limit = 5))
    }

    @Test
    fun genreLabelTitleCasesSlug() {
        assertEquals("First Person Shooter", genreLabel("first-person-shooter"))
        assertEquals("Puzzle", genreLabel("puzzle"))
    }
}
