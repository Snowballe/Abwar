package io.github.snowballe.abwar.engine

import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomCardsTest {
    private fun error(text: String, duration: Int? = null) = CardRules.validate(CardDraft(text, duration))

    @Test
    fun validateReportsEachProblem() {
        assertEquals(DraftError.Empty, error("   \n "))
        assertEquals(DraftError.TooLong(280), error("a".repeat(281)))
        assertNull(error("a".repeat(280)))
        assertEquals(DraftError.TooManyPlayers(3), error("%plr% %plr% %plr% %plr%"))
        assertNull(error("%plr% %plr% %plr% boivent %gog%"))
        assertEquals(DraftError.MalformedTag("%plr"), error("%plr boit %gog%"))
        assertEquals(DraftError.MalformedTag("\$gog"), error("%plr% boit \$gog"))
        assertEquals(DraftError.MalformedTag("plr%"), error("plr% boit"))
        assertEquals(DraftError.BadDuration(1, 20), error("Règle", 0))
        assertEquals(DraftError.BadDuration(1, 20), error("Règle", 21))
        assertNull(error("Règle", 20))
    }

    @Test
    fun ordinaryWordsAreNotTags() {
        assertNull(error("Le pédagogue de la synagogue boit %gog% gorgées, 100 % garanti"))
    }

    @Test
    fun previewUsesGivenNamesThenPlaceholders() {
        val draft = CardDraft("%plr% galoche %plr% devant %plr% et boit %gog%")
        assertEquals("Paul galoche Léa devant Joueur 3 et boit 4", CardRules.preview(draft, listOf("Paul", "Léa"), 4))
        assertEquals("Personne ne boit", CardRules.preview(CardDraft("  Personne ne boit "), emptyList(), 4))
        assertEquals("%gog% boit 2", CardRules.preview(CardDraft("%plr% boit %gog%"), listOf("%gog%"), 2), "un nom n'est pas réécrit")
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val drafts = listOf(
            CardDraft("Ceux qui ont déjà dit « je t'aime » bourrés boivent %gog% 🍻"),
            CardDraft("Pendant 3 cartes, %plr% parle avec l'accent \"marseillais\"\net chante", durationCards = 3),
        )
        assertEquals(drafts, CustomDeck.decode(CustomDeck.encode(drafts)))
        assertEquals(emptyList(), CustomDeck.decode(CustomDeck.encode(emptyList())))
    }

    @Test
    fun decodeToleratesSurroundingText() {
        val shared = "Mes cartes Abwar, à coller dans l'appli :\n" + CustomDeck.encode(listOf(CardDraft("Tout le monde boit"))) + "\n🍻 à samedi"
        assertEquals(listOf(CardDraft("Tout le monde boit")), CustomDeck.decode(shared))
    }

    @Test
    fun decodeRefusesWhatIsNotADeck() {
        assertFailsWith<IllegalArgumentException> { CustomDeck.decode("salut ça va ?") }
        assertFailsWith<IllegalArgumentException> { CustomDeck.decode("{pas du json}") }
        assertFailsWith<IllegalArgumentException> { CustomDeck.decode("""{"abwar":99,"cards":[]}""") }
    }

    @Test
    fun decodeKeepsInvalidDraftsForTheAppToShow() {
        val decoded = CustomDeck.decode("""{"abwar":1,"cards":[{"text":""},{"text":"ok","durationCards":50}]}""")
        assertEquals(listOf(DraftError.Empty, DraftError.BadDuration(1, 20)), decoded.map { CardRules.validate(it) })
    }

    @Test
    fun customCardsPlayAlongsideTheOfficialDeck() {
        val official = CardLoader.parse(File(checkNotNull(System.getProperty("abwar.questions"))).readText())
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
