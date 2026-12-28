package io.github.snowballe.abwar.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameEngineTest {
    private fun card(id: Int, text: String) = Card(id, text)

    private fun drawAll(engine: GameEngine): List<DrawnCard> = generateSequence { engine.next() }.toList()

    @Test
    fun fourPlayerCardIsExcludedWithThreePlayers() {
        val cards = listOf(card(1, "%plr% et %plr% trinquent avec %plr% et %plr%"), card(2, "%plr% boit %gog%"), card(3, "Tout le monde boit"))
        repeat(200) { seed ->
            val engine = GameEngine(cards, Players.of("Paul", "Léa", "Zoé"), Difficulty.EASY, Random(seed))
            assertEquals(2, engine.deckSize)
            assertTrue(drawAll(engine).none { it.card.id == 1 })
        }
    }

    @Test
    fun onlyTooBigCardsGivesEmptyGame() {
        val engine = GameEngine(listOf(card(1, "%plr% %plr% %plr% %plr%")), Players.of("A", "B", "Z"), Difficulty.EASY, Random(0))
        assertTrue(engine.isOver)
        assertNull(engine.next())
    }

    @Test
    fun playersOfACardAreDistinct() {
        val cards = (1..60).map { card(it, "%plr% galoche %plr% devant %plr%") }
        repeat(50) { seed ->
            val engine = GameEngine(cards, Players.of("A", "B", "C"), Difficulty.MEDIUM, Random(seed))
            drawAll(engine).forEach { drawn ->
                assertEquals(3, drawn.players.toSet().size)
                assertFalse(drawn.text.contains(PLAYER_TAG))
            }
        }
    }

    @Test
    fun sipsStayInRangeAndAreDrawnOncePerCard() {
        val cards = (1..60).map { card(it, "Bois %gog%, puis donne %gog%") }
        for (difficulty in Difficulty.entries) {
            val seen = mutableSetOf<Int>()
            repeat(30) { seed ->
                drawAll(GameEngine(cards, Players.of("A", "B", "Z"), difficulty, Random(seed))).forEach { drawn ->
                    val sips = assertNotNull(drawn.sips)
                    assertTrue(sips in difficulty.sips, "$sips hors de ${difficulty.sips}")
                    assertEquals("Bois $sips, puis donne $sips", drawn.text)
                    seen += sips
                }
            }
            assertEquals(difficulty.sips.toSet(), seen, "toute la fourchette de $difficulty est atteinte")
        }
    }

    @Test
    fun cardWithoutSipsTagHasNoSips() {
        val drawn = GameEngine(listOf(card(1, "Cul sec")), Players.of("A", "B", "Z"), Difficulty.HARD, Random(0)).next()
        assertNull(assertNotNull(drawn).sips)
    }

    @Test
    fun gameEndsAfterMaxCards() {
        val engine = GameEngine((1..80).map { card(it, "Carte $it") }, Players.of("A", "B", "Z"), Difficulty.EASY, Random(1))
        val drawn = drawAll(engine)
        assertEquals(50, drawn.size)
        assertEquals(50, drawn.map { it.card.id }.toSet().size, "tirage sans remise")
        assertTrue(engine.isOver)
        assertNull(engine.next(), "appel répété après la fin sans effet")
        assertEquals(50, engine.cardsDrawn)
    }

    @Test
    fun gameEndsWhenDeckIsEmpty() {
        val engine = GameEngine((1..7).map { card(it, "Carte $it") }, Players.of("A", "B", "Z"), Difficulty.EASY, Random(1))
        assertEquals(7, drawAll(engine).size)
        assertTrue(engine.isOver)
    }

    @Test
    fun duplicateNamesAreRefused() {
        assertFailsWith<IllegalArgumentException> { Players.of("Paul", "Léa", "Paul") }
        assertFailsWith<IllegalArgumentException> { Players.of("Paul", " paul ") }
        assertFailsWith<IllegalArgumentException> { Players.of("Paul", "") }
        assertFailsWith<IllegalArgumentException> { Players.of("Paul") }
        assertEquals(listOf("Paul", "Léa", "Zoé"), Players.of(" Paul", "Léa ", "Zoé").names)
        assertFailsWith<IllegalArgumentException> { Players.of("Jean Marc", "jean  marc", "Zoé") }
        assertEquals(listOf("Jean Marc", "Léa", "Zoé"), Players.of("Jean   Marc", "Léa", "Zoé").names)
    }

    @Test
    fun validateExplainsTheFirstProblem() {
        assertEquals(PlayersError.EmptyName, Players.validate(listOf("Paul", " ")))
        assertEquals(PlayersError.Duplicate("Paul"), Players.validate(listOf("Paul", "Léa", "paul")))
        assertEquals(PlayersError.TooFew(3), Players.validate(listOf("Paul", "Léa")))
        assertNull(Players.validate(listOf("Paul", "Léa", "Zoé")))
    }

    @Test
    fun scoresAndDistribution() {
        val engine = GameEngine(emptyList(), Players.of("A", "B", "C"), Difficulty.EASY, Random(0))
        engine.addSips("A", 11)
        engine.addSips("B", 5)
        engine.addSips("C", 2)
        engine.addSips("C", -5)
        assertEquals(0, engine.score("C"), "pas de score négatif")
        assertEquals(
            listOf(PlayerResult("A", 11, 3), PlayerResult("B", 5, 1), PlayerResult("C", 0, 0)),
            engine.results(),
        )
        assertFailsWith<IllegalArgumentException> { engine.addSips("Z", 1) }
        assertEquals(listOf(0, 1, 1, 1, 1, 1, 2, 2, 20), listOf(0, 1, 4, 5, 3, 2, 6, 10, 100).map(GameEngine::toDistribute))
    }

    @Test
    fun bottomsUpCountsFifteenSips() {
        fun counted(text: String) = GameEngine(listOf(card(1, text)), Players.of("A", "B", "C"), Difficulty.EASY, Random(0)).next()!!.countedSips
        assertEquals(BOTTOMS_UP_SIPS, counted("%plr% finis ton verre. Chien."))
        assertEquals(BOTTOMS_UP_SIPS, counted("Le racisto doit cul-sec son verre"))
        assertNull(counted("Celui qui a fini son verre en dernier distribue"))
        assertTrue(counted("%plr% boit %gog%, cul sec si tu mens")!! in Difficulty.EASY.sips, "les gorgées de la carte priment")
    }

    @Test
    fun oneSipIsSingular() {
        assertEquals("A boit 1 gorgée, B 1 goulette, puis 1", GameEngine.render("%plr% boit %gog% gorgées, %plr% %gog% goulettes, puis %gog%", listOf("A", "B"), 1))
        assertEquals("A boit 3 gorgées.", GameEngine.render("%plr% boit %gog% gorgées.", listOf("A"), 3))
    }

    @Test
    fun playerNameIsNotRewritten() {
        val drawn = GameEngine(listOf(card(1, "%plr% boit %gog%")), Players.of("%gog%", "%plr%", "Zoé"), Difficulty.EASY, Random(0)).next()
        val d = assertNotNull(drawn)
        assertEquals("${d.players[0]} boit ${d.sips}", d.text)
    }

    @Test
    fun replayFromSeedResumesTheSameGame() {
        // Ce que fait l'appli après la mort du processus : même graine, on rejoue n tirages, la suite est identique.
        val cards = (1..60).map { if (it % 3 == 0) card(it, "%plr% boit %gog%") else card(it, "%plr% et %plr% trinquent") }
        val players = Players.of("A", "B", "C")
        fun engine() = GameEngine(cards, players, Difficulty.HARD, Random(42))
        val reference = drawAll(engine())
        for (n in listOf(0, 1, 17, 49)) {
            val replayed = engine()
            repeat(n) { replayed.next() }
            assertEquals(reference.drop(n), drawAll(replayed), "reprise après $n cartes")
        }
    }
}
