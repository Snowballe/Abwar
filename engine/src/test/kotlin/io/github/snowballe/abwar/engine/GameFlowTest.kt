package io.github.snowballe.abwar.engine

import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Répartition des joueurs, cartes récentes, joueurs qui vont et viennent, durée, sauvegarde. */
class GameFlowTest {
    private fun solo(id: Int) = Card(id, "%plr% boit %gog%")
    private fun drawAll(engine: GameEngine) = generateSequence { engine.next() }.toList()

    @Test
    fun citationsAreSpreadEvenly() {
        val players = Players.of("A", "B", "C", "D", "E")
        repeat(100) { seed ->
            val engine = GameEngine((1..60).map(::solo), players, Difficulty.EASY, Random(seed))
            drawAll(engine)
            val counts = engine.citations().values
            assertTrue(counts.max() - counts.min() <= 2, "seed $seed : $counts")
        }
    }

    @Test
    fun spreadingIsStillRandom() {
        // Le premier cité n'est pas toujours le même, et deux parties diffèrent.
        val firsts = (0 until 200).map { seed ->
            GameEngine((1..10).map(::solo), Players.of("A", "B", "C", "D"), Difficulty.EASY, Random(seed)).next()!!.players.single()
        }
        assertEquals(setOf("A", "B", "C", "D"), firsts.toSet())
        val a = drawAll(GameEngine((1..60).map(::solo), Players.of("A", "B", "C"), Difficulty.EASY, Random(1))).map { it.players }
        val b = drawAll(GameEngine((1..60).map(::solo), Players.of("A", "B", "C"), Difficulty.EASY, Random(2))).map { it.players }
        assertTrue(a != b)
    }

    @Test
    fun recentlySeenCardsComeLast() {
        val cards = (1..80).map { Card(it, "Carte $it") }
        val seen = (1..50).toSet()
        val drawn = drawAll(GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(3), recentlySeen = seen))
        assertEquals((51..80).toSet(), drawn.take(30).map { it.card.id }.toSet(), "les 30 cartes jamais vues d'abord")
        assertEquals(50, drawn.size)
    }

    @Test
    fun drawnCardIdsFeedTheNextGame() {
        val cards = (1..120).map { Card(it, "Carte $it") }
        val first = GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(4)).also { drawAll(it) }
        val seen = first.drawnCardIds().toSet()
        assertEquals(50, seen.size)
        val second = drawAll(GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(5), recentlySeen = seen))
        assertTrue(second.none { it.card.id in seen })
    }

    @Test
    fun minDifficultyFiltersCards() {
        val cards = listOf(Card(1, "Doux"), Card(2, "Moyen", minDifficulty = Difficulty.MEDIUM), Card(3, "Dur", minDifficulty = Difficulty.HARD))
        fun ids(d: Difficulty) = drawAll(GameEngine(cards, Players.of("A", "B", "Z"), d, Random(0))).map { it.card.id }.toSet()
        assertEquals(setOf(1), ids(Difficulty.EASY))
        assertEquals(setOf(1, 2), ids(Difficulty.MEDIUM))
        assertEquals(setOf(1, 2, 3), ids(Difficulty.HARD))
        val notHard = listOf(Card(1, "Doux"), Card(4, "Pas en difficile", maxDifficulty = Difficulty.MEDIUM))
        fun ids2(d: Difficulty) = drawAll(GameEngine(notHard, Players.of("A", "B", "Z"), d, Random(0))).map { it.card.id }.toSet()
        assertEquals(setOf(1, 4), ids2(Difficulty.EASY))
        assertEquals(setOf(1, 4), ids2(Difficulty.MEDIUM))
        assertEquals(setOf(1), ids2(Difficulty.HARD))
    }

    @Test
    fun playerJoiningMidGameIsCitedAndCardsForMorePlayersOpenUp() {
        val cards = (1..30).map(::solo) + (31..60).map { Card(it, "%plr%, %plr%, %plr% et %plr% trinquent") }
        val engine = GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(6))
        repeat(10) { assertTrue(engine.next()!!.card.id <= 30, "pas de carte à 4 avec 3 joueurs") }
        assertNull(engine.addPlayer("C"))
        assertEquals(PlayersError.Duplicate("C"), engine.addPlayer("c"))
        assertEquals(listOf("A", "B", "Z", "C"), engine.players)
        val rest = drawAll(engine)
        assertTrue(rest.any { it.card.id > 30 }, "les cartes à 4 sortent")
        assertTrue(rest.any { "C" in it.players })
        assertEquals(50, engine.cardsDrawn)
    }

    @Test
    fun playerLeavingKeepsScoreButIsNoLongerCited() {
        val engine = GameEngine((1..60).map(::solo), Players.of("A", "B", "C", "D"), Difficulty.EASY, Random(7))
        engine.next()
        engine.addSips("D", 4)
        assertNull(engine.removePlayer("D"))
        assertEquals(PlayersError.TooFew(3), engine.removePlayer("B"))
        assertTrue(drawAll(engine).none { "D" in it.players })
        assertEquals(4, engine.results().first { it.name == "D" }.sipsDrunk)
        assertNull(engine.addPlayer("D"))
        assertEquals(4, engine.score("D"), "un joueur revenu retrouve son score")
    }

    @Test
    fun gameLengths() {
        val cards = (1..40).map { Card(it, "Carte $it") }
        assertEquals(25, drawAll(GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(8), maxCards = GameLength.SHORT.cards)).size)
        val endless = GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(8), maxCards = GameLength.ENDLESS.cards)
        val ids = List(130) { assertNotNull(endless.next()).card.id }
        assertNull(endless.totalCards)
        assertTrue(!endless.isOver)
        assertEquals(cards.map { it.id }.toSet(), ids.take(40).toSet(), "chaque carte une fois avant de remélanger")
        assertEquals(cards.map { it.id }.toSet(), ids.subList(40, 80).toSet())
    }

    @Test
    fun snapshotRestoresTheSameGame() {
        val cards = (1..30).map(::solo) + listOf(Card(90, "Pendant 3 cartes, %plr% chuchote", durationCards = 3)) + (31..70).map { Card(it, "Carte $it") }
        val json = Json
        repeat(20) { seed ->
            val engine = GameEngine(cards, Players.of("A", "B", "C"), Difficulty.MEDIUM, Random(seed))
            repeat(12) { engine.next() }
            engine.addSips("B", 3)
            engine.addPlayer("D")
            val state = json.decodeFromString(GameState.serializer(), json.encodeToString(GameState.serializer(), engine.snapshot()))
            val restored = GameEngine.restore(state, cards, Random(999))
            assertEquals(engine.current, restored.current)
            assertEquals(engine.activeRules, restored.activeRules)
            assertEquals(engine.results(), restored.results())
            assertEquals(engine.players, restored.players)
            assertEquals(engine.citations(), restored.citations())
            assertEquals(engine.cardsDrawn, restored.cardsDrawn)
            // La suite peut différer (autre aléa), mais avec les mêmes cartes restantes.
            assertEquals(drawAll(engine).map { it.card.id }.toSet(), drawAll(restored).map { it.card.id }.toSet())
        }
    }

    @Test
    fun restoreSurvivesADeletedCustomCard() {
        val cards = (1..60).map(::solo) + Card(100_000, "Perso %plr%")
        val engine = GameEngine(cards, Players.of("A", "B", "Z"), Difficulty.EASY, Random(10), recentlySeen = (1..60).toSet())
        val first = engine.next()!!
        assertEquals(100_000, first.card.id, "la carte perso jamais vue sort en premier")
        val restored = GameEngine.restore(engine.snapshot(), cards.dropLast(1), Random(0))
        assertEquals(first.text, restored.current?.text, "la carte affichée reste affichée")
        assertEquals(49, drawAll(restored).size)
    }
}
