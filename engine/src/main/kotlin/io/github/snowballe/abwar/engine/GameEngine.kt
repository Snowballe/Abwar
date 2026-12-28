package io.github.snowballe.abwar.engine

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Une carte tirée, prête à afficher. */
data class DrawnCard(
    val card: Card,
    val text: String,
    val players: List<String>,
    /** Gorgées tirées pour `%gog%`, ou null si la carte n'en contient pas. */
    val sips: Int?,
    /** Règle posée par cette carte, si elle a un `durationCards`. */
    val rule: Rule? = null,
    /** Règles qui ne s'appliquent plus à partir de cette carte, dans l'ordre où elles ont été posées. */
    val expiredRules: List<Rule> = emptyList(),
) {
    /** Gorgées proposées au score en un tap : celles de la carte, ou [BOTTOMS_UP_SIPS] pour un cul sec. */
    val countedSips: Int? get() = sips ?: BOTTOMS_UP_SIPS.takeIf { card.bottomsUp }
}

/**
 * Règle posée par la carte n° [postedAt] (1 pour la première carte tirée). Elle couvre les cartes
 * [postedAt] + 1 à [lastCard], et son expiration est signalée avec la carte [lastCard] + 1.
 * [text] est celui de la pose : mêmes joueurs, mêmes gorgées.
 */
data class Rule(
    val card: Card,
    val text: String,
    val players: List<String>,
    val sips: Int?,
    val postedAt: Int,
) {
    val durationCards: Int get() = checkNotNull(card.durationCards)
    val lastCard: Int get() = postedAt + durationCards
}

/** Règle en cours ; [remainingCards] = cartes encore à tirer sous la règle (0 : la carte affichée est la dernière). */
data class ActiveRule(val rule: Rule, val remainingCards: Int)

data class PlayerResult(val name: String, val sipsDrunk: Int, val toDistribute: Int)

/** Durée d'une partie, en cartes ; [cards] null : sans fin, le paquet est remélangé quand il est épuisé. */
enum class GameLength(val cards: Int?) {
    SHORT(25),
    NORMAL(50),
    ENDLESS(null),
}

/**
 * Moteur d'une partie. Pur : aucune API de plateforme, l'aléa vient de [random].
 *
 * - Les cartes déjà vues récemment ([recentlySeen]) passent après les autres.
 * - Une carte n'est tirée que s'il y a assez de joueurs pour tous ses `%plr%` au moment du tirage.
 * - Les joueurs cités sont tirés au hasard en favorisant les moins cités jusque-là : le hasard pur
 *   paraît injuste en soirée (un joueur cité 15 fois, un autre 3).
 * - Les joueurs peuvent arriver et partir en cours de partie.
 * - [snapshot] et [restore] sauvegardent et reprennent la partie à l'identique.
 */
class GameEngine private constructor(
    private val cardsById: Map<Int, Card>,
    val difficulty: Difficulty,
    /** Nombre de cartes de la partie, ou null si elle est sans fin. */
    val maxCards: Int?,
    private val random: Random,
    private var deck: MutableList<Card>,
    private var position: Int,
    private var drawn: Int,
    private val active: MutableList<String>,
    private val scores: LinkedHashMap<String, Int>,
    private val citations: MutableMap<String, Int>,
    private val rules: MutableList<Rule>,
    current: DrawnCard?,
) {
    constructor(
        cards: List<Card>,
        players: Players,
        difficulty: Difficulty,
        random: Random,
        maxCards: Int? = DEFAULT_MAX_CARDS,
        recentlySeen: Set<Int> = emptySet(),
    ) : this(
        cardsById = cards.associateBy { it.id },
        difficulty = difficulty,
        maxCards = maxCards?.also { require(it > 0) { "maxCards doit être positif" } },
        random = random,
        deck = shuffleDeck(cards.filter { it.playableAt(difficulty) }, recentlySeen, random),
        position = 0,
        drawn = 0,
        active = players.names.toMutableList(),
        scores = players.names.associateWithTo(LinkedHashMap()) { 0 },
        citations = players.names.associateWithTo(mutableMapOf()) { 0 },
        rules = mutableListOf(),
        current = null,
    )

    /** Dernière carte tirée, encore affichée. */
    var current: DrawnCard? = current
        private set

    /** Joueurs présents, dans l'ordre d'arrivée. */
    val players: List<String> get() = active.toList()

    val cardsDrawn: Int get() = drawn

    /** Cartes de la partie : [maxCards] borné par les cartes jouables avec les joueurs présents ; sans fin : null. */
    val totalCards: Int? get() = maxCards?.let { minOf(it, drawn + remainingPlayable()) }

    /** [totalCards], ou pour une partie sans fin les cartes tirées plus celles qui restent avant remélange. */
    val deckSize: Int get() = totalCards ?: (drawn + remainingPlayable())

    val isOver: Boolean get() = (maxCards != null && drawn >= maxCards) || (maxCards != null && remainingPlayable() == 0)

    /** Règles en cours après la dernière carte tirée, dans l'ordre de pose. Celles encore actives en fin de partie y restent. */
    val activeRules: List<ActiveRule> get() = rules.map { ActiveRule(it, it.lastCard - drawn) }

    /** Tire la carte suivante, ou null si la partie est finie (appel répété sans effet). */
    fun next(): DrawnCard? {
        if (isOver) return null
        val card = takePlayable() ?: return null
        drawn++
        val expired = rules.filter { it.lastCard < drawn }
        rules.removeAll(expired)
        val cited = pickPlayers(card.requiredPlayers)
        cited.forEach { citations[it] = (citations[it] ?: 0) + 1 }
        val sips = if (SIPS_TAG in card.text) random.nextInt(difficulty.sips.first, difficulty.sips.last + 1) else null
        val text = render(card.text, cited, sips)
        val rule = card.durationCards?.let { Rule(card, text, cited, sips, postedAt = drawn) }?.also { rules += it }
        return DrawnCard(card, text, cited, sips, rule, expired).also { current = it }
    }

    /** Un joueur arrive en cours de partie. Il commence à 0 et sera cité en priorité. */
    fun addPlayer(name: String): PlayersError? {
        val error = Players.validate(active + name)
        if (error != null) return error
        val normalized = Players.of(active + name).names.last()
        active += normalized
        // Un joueur revenu retrouve son score ; un nouveau part de 0.
        scores.putIfAbsent(normalized, 0)
        // Aligné sur le moins cité pour ne pas être visé à chaque carte pour rattraper son retard.
        citations[normalized] = active.minOf { citations[it] ?: 0 }
        return null
    }

    /** Un joueur part. Son score reste au classement. Refusé s'il ne resterait pas assez de joueurs. */
    fun removePlayer(name: String): PlayersError? {
        if (name !in active) return null
        if (active.size - 1 < Players.MIN_PLAYERS) return PlayersError.TooFew(Players.MIN_PLAYERS)
        active -= name
        return null
    }

    fun score(player: String): Int = scores[player] ?: throw IllegalArgumentException("Joueur inconnu : $player")

    /** Ajoute [delta] gorgées bues (négatif pour corriger) ; le score ne descend pas sous 0. */
    fun addSips(player: String, delta: Int) {
        scores[player] = (score(player) + delta).coerceAtLeast(0)
    }

    /** Nombre de fois où chaque joueur présent a été cité. */
    fun citations(): Map<String, Int> = active.associateWith { citations[it] ?: 0 }

    /** Classement par gorgées bues, décroissant ; à égalité, ordre d'arrivée. Les joueurs partis y restent. */
    fun results(): List<PlayerResult> =
        scores.entries
            .sortedByDescending { it.value }
            .map { PlayerResult(it.key, it.value, toDistribute(it.value)) }

    /** Ids des cartes tirées dans cette partie, pour les faire passer en dernier à la suivante. */
    fun drawnCardIds(): List<Int> = deck.take(position).map { it.id }

    /** État complet, sérialisable, pour reprendre la partie après la mort du processus. */
    fun snapshot(): GameState = GameState(
        difficulty = difficulty,
        maxCards = maxCards,
        deck = deck.map { it.id },
        position = position,
        drawn = drawn,
        players = active.toList(),
        scores = scores.entries.map { ScoreState(it.key, it.value) },
        citations = citations.entries.map { ScoreState(it.key, it.value) },
        rules = rules.map { it.toState() },
        current = current?.let { c ->
            CurrentState(c.card.id, c.text, c.players, c.sips, c.rule != null, c.expiredRules.map { it.toState() })
        },
    )

    /** Retire une carte jouable du paquet, en remélangeant si la partie est sans fin et le paquet épuisé. */
    private fun takePlayable(): Card? {
        repeat(2) {
            val index = (position until deck.size).firstOrNull { deck[it].requiredPlayers <= active.size }
            if (index != null) {
                // La carte prise remonte à la position courante : l'ordre déjà tiré reste lisible pour snapshot.
                val card = deck.removeAt(index)
                deck.add(position++, card)
                return card
            }
            if (maxCards != null) return null
            // Sans fin : on remélange, les cartes de ce tour passant après les autres.
            val seen = deck.map { it.id }.toSet()
            deck = shuffleDeck(deck, seen, random)
            position = 0
        }
        return null
    }

    private fun remainingPlayable(): Int = (position until deck.size).count { deck[it].requiredPlayers <= active.size }

    /**
     * [count] joueurs distincts. Seuls les joueurs à au plus une citation du moins cité sont éligibles,
     * et le moins cité a [LEAST_CITED_WEIGHT] fois plus de chances : l'écart reste borné sans que l'ordre
     * devienne prévisible.
     */
    private fun pickPlayers(count: Int): List<String> {
        val pool = active.toMutableList()
        return List(count) {
            val least = pool.minOf { citations[it] ?: 0 }
            val eligible = pool.filter { (citations[it] ?: 0) <= least + 1 }
            val weights = eligible.map { if ((citations[it] ?: 0) == least) LEAST_CITED_WEIGHT else 1.0 }
            var roll = random.nextDouble() * weights.sum()
            val chosen = eligible[weights.indices.firstOrNull { i -> (roll - weights[i]).also { roll = it } < 0 } ?: eligible.lastIndex]
            pool.remove(chosen)
            chosen
        }
    }

    private fun Rule.toState() = RuleState(card.id, card.durationCards ?: 1, text, players, sips, postedAt)

    companion object {
        const val DEFAULT_MAX_CARDS = 50
        const val DISTRIBUTE_PERCENT = 20
        private const val LEAST_CITED_WEIGHT = 3.0

        /** Gorgées à distribuer : 20 % des gorgées bues, arrondi au supérieur. */
        fun toDistribute(sipsDrunk: Int): Int = (sipsDrunk * DISTRIBUTE_PERCENT + 99) / 100

        /**
         * Reprend une partie sauvegardée. [cards] doit contenir les cartes de la partie ; une carte
         * disparue entre-temps (carte perso supprimée) est simplement retirée du paquet.
         */
        fun restore(state: GameState, cards: List<Card>, random: Random): GameEngine {
            val byId = cards.associateBy { it.id }
            fun ruleOf(r: RuleState) = Rule(
                byId[r.cardId] ?: Card(r.cardId, r.text, durationCards = r.durationCards),
                r.text, r.players, r.sips, r.postedAt,
            )
            val deck = state.deck.mapNotNull { byId[it] }.toMutableList()
            val removedBefore = state.deck.take(state.position).count { it !in byId }
            val current = state.current?.let { c ->
                val card = byId[c.cardId] ?: Card(c.cardId, c.text)
                val rules = state.rules.map(::ruleOf)
                DrawnCard(card, c.text, c.players, c.sips, rules.firstOrNull { c.postsRule && it.card.id == c.cardId }, c.expired.map(::ruleOf))
            }
            return GameEngine(
                cardsById = byId,
                difficulty = state.difficulty,
                maxCards = state.maxCards,
                random = random,
                deck = deck,
                position = (state.position - removedBefore).coerceIn(0, deck.size),
                drawn = state.drawn,
                active = state.players.toMutableList(),
                scores = state.scores.associateTo(LinkedHashMap()) { it.name to it.value },
                citations = state.citations.associateTo(mutableMapOf()) { it.name to it.value },
                rules = state.rules.map(::ruleOf).toMutableList(),
                current = current,
            )
        }

        /** Mélange [cards] en plaçant celles de [recentlySeen] après les autres. */
        private fun shuffleDeck(cards: List<Card>, recentlySeen: Set<Int>, random: Random): MutableList<Card> {
            val (seen, fresh) = cards.partition { it.id in recentlySeen }
            return (fresh.shuffled(random) + seen.shuffled(random)).toMutableList()
        }

        private val sipsWord = Regex(Regex.escape(SIPS_TAG) + """(\s+)(gorgée|goulette)s\b""")

        /** `%gog%` devient le nombre ; « 1 gorgées » s'accorde au singulier. */
        private fun renderSips(part: String, sips: Int): String =
            part.replace(sipsWord) { m -> if (sips == 1) "1${m.groupValues[1]}${m.groupValues[2]}" else "$sips${m.groupValues[1]}${m.groupValues[2]}s" }
                .replace(SIPS_TAG, sips.toString())

        /** Remplace les marqueurs dans le texte de la carte seulement, jamais dans les noms insérés. */
        internal fun render(text: String, cited: List<String>, sips: Int?): String {
            val parts = text.split(PLAYER_TAG)
            check(parts.size - 1 == cited.size) { "Nombre de joueurs incohérent" }
            return buildString {
                parts.forEachIndexed { i, part ->
                    append(if (sips == null) part else renderSips(part, sips))
                    if (i < cited.size) append(cited[i])
                }
            }
        }
    }
}

/** État sérialisable d'une partie, produit par [GameEngine.snapshot]. */
@Serializable
data class GameState(
    val difficulty: Difficulty,
    val maxCards: Int?,
    val deck: List<Int>,
    val position: Int,
    val drawn: Int,
    val players: List<String>,
    val scores: List<ScoreState>,
    val citations: List<ScoreState>,
    val rules: List<RuleState>,
    val current: CurrentState?,
)

@Serializable
data class ScoreState(val name: String, val value: Int)

@Serializable
data class RuleState(
    val cardId: Int,
    val durationCards: Int,
    val text: String,
    val players: List<String>,
    val sips: Int?,
    val postedAt: Int,
)

@Serializable
data class CurrentState(
    val cardId: Int,
    val text: String,
    val players: List<String>,
    val sips: Int?,
    val postsRule: Boolean,
    val expired: List<RuleState>,
)
