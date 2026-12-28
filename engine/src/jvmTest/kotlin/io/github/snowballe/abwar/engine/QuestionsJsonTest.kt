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
        val invalid = cards.associate { it.id to CardRules.validate(CardDraft(it.text, it.durationCards)) }.filterValues { it != null }
        assertEquals(emptyMap(), invalid, "les cartes officielles suivent les mêmes règles que les cartes perso")
        val badAssets = cards.mapNotNull { it.backgroundAsset }.filterNot { it.startsWith("images/") }
        assertEquals(emptyList(), badAssets, "chemin relatif au dossier assets de l'appli")
    }

    @Test
    fun smallestGamesNeverCrashNorCiteTooManyPlayers() {
        val players = Players.of("Paul", "Léa", "Zoé")
        repeat(500) { seed ->
            val engine = GameEngine(cards, players, Difficulty.HARD, Random(seed))
            var count = 0
            while (true) {
                val drawn = engine.next() ?: break
                count++
                assertTrue(drawn.card.requiredPlayers <= 3)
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

    @Test
    fun customCardsPlayAlongsideTheOfficialDeck() {
        val official = cards
        val custom = CustomDeck.toCards(
            listOf(CardDraft("  %plr% boit %gog%  "), CardDraft("Pendant 2 cartes, %plr% chuchote", durationCards = 2)),
        )
        assertEquals(listOf(100_000, 100_001), custom.map { it.id })
        assertEquals("%plr% boit %gog%", custom[0].text)
        val all = official + custom
        assertEquals(all.size, all.map { it.id }.toSet().size, "aucun id en double")
        assertTrue(official.all { it.id < CustomDeck.FIRST_ID })

        var seenCustom = false
        repeat(200) { seed ->
            val engine = GameEngine(all, Players.of("Paul", "Léa", "Zoé"), Difficulty.MEDIUM, Random(seed))
            generateSequence { engine.next() }.forEach { drawn ->
                if (drawn.card.id >= CustomDeck.FIRST_ID) seenCustom = true
                assertTrue(PLAYER_TAG !in drawn.text && SIPS_TAG !in drawn.text)
            }
        }
        assertTrue(seenCustom, "les cartes perso sortent en partie")
    }
}
