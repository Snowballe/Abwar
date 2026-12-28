package io.github.snowballe.abwar.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesTest {
    private fun plain(id: Int) = Card(id, "Carte $id")

    /** Moteur sur un paquet dans l'ordre donné : un seul mélange possible si les autres cartes sont identiques. */
    private fun engine(cards: List<Card>, seed: Int = 0, players: Players = Players.of("A", "B", "C")) =
        GameEngine(cards, players, Difficulty.HARD, Random(seed))

    private fun drawAll(engine: GameEngine) = generateSequence { engine.next() }.toList()

    @Test
    fun ruleExpiresExactlyAfterItsDuration() {
        val cards = listOf(Card(100, "Pendant 3 cartes, %plr% parle avec un accent", durationCards = 3)) + (1..9).map(::plain)
        repeat(50) { seed ->
            val e = engine(cards, seed)
            val drawn = drawAll(e)
            val k = drawn.indexOfFirst { it.card.id == 100 } + 1
            val rule = assertNotNull(drawn[k - 1].rule)
            assertEquals(k, rule.postedAt)
            assertEquals(k + 3, rule.lastCard)
            drawn.forEachIndexed { i, d ->
                val n = i + 1
                if (n == k + 4) assertEquals(listOf(rule), d.expiredRules) else assertEquals(emptyList(), d.expiredRules, "carte $n")
            }
        }
    }

    @Test
    fun activeRulesCountDown() {
        val cards = listOf(Card(100, "Règle", durationCards = 2), plain(1), plain(2), plain(3))
        val e = GameEngine(cards, Players.of("A", "B"), Difficulty.EASY, Random(0), maxCards = 4)
        val seen = mutableListOf<Pair<Int, List<Int>>>()
        while (true) {
            val d = e.next() ?: break
            seen += d.card.id to e.activeRules.map { it.remainingCards }
        }
        val k = seen.indexOfFirst { it.first == 100 }
        assertEquals(listOf(2), seen[k].second)
        if (k + 1 < seen.size) assertEquals(listOf(1), seen[k + 1].second)
        if (k + 2 < seen.size) assertEquals(listOf(0), seen[k + 2].second)
        if (k + 3 < seen.size) assertEquals(emptyList(), seen[k + 3].second)
    }

    /** Premier seed dont le tirage commence par [prefix]. */
    private fun seedStartingWith(cards: List<Card>, prefix: List<Int>): Int =
        (0..5000).first { s -> drawAll(engine(cards, s)).map { it.card.id }.take(prefix.size) == prefix }

    @Test
    fun severalRulesExpiringOnTheSameCardComeInPostingOrder() {
        // R1 posée à la carte 1 pour 3 cartes, R2 à la carte 2 pour 2 cartes : les deux couvrent jusqu'à la carte 4.
        val cards = listOf(Card(101, "R1 %plr%", durationCards = 3), Card(102, "R2 %gog%", durationCards = 2)) + (1..6).map(::plain)
        val drawn = drawAll(engine(cards, seedStartingWith(cards, listOf(101, 102))))
        assertEquals(listOf(4, 4), drawn.take(2).map { assertNotNull(it.rule).lastCard })
        assertEquals(listOf(emptyList(), emptyList(), emptyList(), emptyList(), listOf(101, 102)), drawn.take(5).map { d -> d.expiredRules.map { it.card.id } })
        assertTrue(drawn.drop(5).all { it.expiredRules.isEmpty() })
    }

    @Test
    fun bothRulesActiveTogether() {
        val cards = listOf(Card(101, "R1", durationCards = 5), Card(102, "R2", durationCards = 5)) + (1..6).map(::plain)
        val e = engine(cards, seedStartingWith(cards, listOf(101, 102)))
        e.next(); e.next()
        assertEquals(listOf(101 to 4, 102 to 5), e.activeRules.map { it.rule.card.id to it.remainingCards })
        repeat(4) { e.next() }
        assertEquals(listOf(101 to 0, 102 to 1), e.activeRules.map { it.rule.card.id to it.remainingCards }, "carte 6 : dernière sous R1")
        assertEquals(listOf(101), assertNotNull(e.next()).expiredRules.map { it.card.id })
        assertEquals(listOf(102 to 0), e.activeRules.map { it.rule.card.id to it.remainingCards })
        assertEquals(listOf(102), assertNotNull(e.next()).expiredRules.map { it.card.id })
        assertEquals(emptyList(), e.activeRules)
    }

    @Test
    fun ruleStillActiveAtEndOfGameIsIgnored() {
        val cards = listOf(Card(100, "Longue règle", durationCards = 99)) + (1..4).map(::plain)
        val e = engine(cards)
        val drawn = drawAll(e)
        assertTrue(e.isOver)
        assertTrue(drawn.all { it.expiredRules.isEmpty() })
        assertNull(e.next())
        assertEquals(listOf(100), e.activeRules.map { it.rule.card.id })
    }

    @Test
    fun renderedTextIsStableFromPostingToExpiry() {
        val cards = listOf(Card(100, "Pendant 2 cartes, %plr% boit %gog% s'il parle à %plr%", durationCards = 2)) +
            (1..20).map { Card(it, "%plr% et %plr% boivent %gog%") }
        repeat(50) { seed ->
            val drawn = drawAll(engine(cards, seed))
            val posed = drawn.firstOrNull { it.card.id == 100 } ?: return@repeat
            val rule = assertNotNull(posed.rule)
            assertEquals(posed.text, rule.text)
            assertEquals(posed.players, rule.players)
            assertEquals(posed.sips, rule.sips)
            val expired = drawn.flatMap { it.expiredRules }
            if (rule.lastCard < drawn.size) assertEquals(listOf(rule), expired)
        }
    }

    @Test
    fun cardWithoutDurationPosesNoRule() {
        val d = assertNotNull(engine(listOf(plain(1))).next())
        assertNull(d.rule)
        assertEquals(emptyList(), d.expiredRules)
    }

    @Test
    fun durationIsReadFromJsonAndMustBePositive() {
        val cards = CardLoader.parse("""[{"id":1,"question":"a","durationCards":5},{"id":2,"question":"b"}]""")
        assertEquals(listOf(5, null), cards.map { it.durationCards })
        assertFailsWith<IllegalArgumentException> { CardLoader.parse("""[{"id":1,"question":"a","durationCards":0}]""") }
    }
}
