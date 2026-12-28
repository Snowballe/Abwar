package io.github.snowballe.abwar.engine

import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Vérifie le vrai paquet de l'appli : `app/src/main/assets/questions.json`. */
class QuestionsJsonTest {
    private val cards: List<Card> =
        CardLoader.parse(File(checkNotNull(System.getProperty("abwar.questions"))).readText())

    @Test
    fun deckIsWellFormed() {
        assertTrue(cards.size >= GameEngine.DEFAULT_MAX_CARDS, "assez de cartes pour une partie complète")
        assertTrue(cards.all { it.text.isNotBlank() })
        val clean = cards.associate { it.id to it.text.replace(PLAYER_TAG, "").replace(SIPS_TAG, "") }
        val unknownTags = clean.filterValues { Regex("[%$][a-z]+|plr|gog").containsMatchIn(it) }.keys
        assertEquals(emptySet(), unknownTags, "seuls %plr% et %gog% sont reconnus")
        val badAssets = cards.mapNotNull { it.backgroundAsset }.filterNot { it.startsWith("images/") }
        assertEquals(emptyList(), badAssets, "chemin relatif au dossier assets de l'appli")
    }

    @Test
    fun twoPlayerGamesNeverCrashNorCiteTooManyPlayers() {
        val players = Players.of("Paul", "Léa")
        repeat(500) { seed ->
            val engine = GameEngine(cards, players, Difficulty.HARD, Random(seed))
            var count = 0
            while (true) {
                val drawn = engine.next() ?: break
                count++
                assertTrue(drawn.card.requiredPlayers <= 2)
                assertEquals(drawn.players.size, drawn.players.toSet().size)
                assertTrue(PLAYER_TAG !in drawn.text && SIPS_TAG !in drawn.text)
            }
            assertEquals(GameEngine.DEFAULT_MAX_CARDS, count)
        }
    }

    @Test
    fun unknownFieldsAreIgnoredAndDuplicateIdsRefused() {
        val json = """[{"id":1,"question":"a","backgroundColor":"#FF0000","backgroundAsset":null,"minPlayers":0}]"""
        assertEquals(Card(1, "a", "#FF0000", null), CardLoader.parse(json).single())
        assertFailsWith<IllegalArgumentException> {
            CardLoader.parse("""[{"id":1,"question":"a"},{"id":1,"question":"b"}]""")
        }
    }
}
