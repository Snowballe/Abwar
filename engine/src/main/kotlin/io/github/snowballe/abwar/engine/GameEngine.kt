package io.github.snowballe.abwar.engine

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
)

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

/**
 * Moteur d'une partie. Pur : aucune API de plateforme, l'aléa vient de [random].
 * Les cartes qui demandent plus de joueurs qu'il n'y en a sont écartées avant le mélange.
 */
class GameEngine(
    cards: List<Card>,
    val players: Players,
    val difficulty: Difficulty,
    private val random: Random,
    maxCards: Int = DEFAULT_MAX_CARDS,
) {
    init {
        require(maxCards > 0) { "maxCards doit être positif" }
    }

    private val deck: List<Card> = cards
        .filter { it.requiredPlayers <= players.size }
        .shuffled(random)
        .take(maxCards)

    private var drawn = 0
    private val rules = mutableListOf<Rule>()
    private val scores: MutableMap<String, Int> = players.names.associateWithTo(LinkedHashMap()) { 0 }

    /** Nombre de cartes de la partie, après filtrage et coupe. */
    val deckSize: Int get() = deck.size
    val cardsDrawn: Int get() = drawn
    val isOver: Boolean get() = drawn >= deck.size

    /** Règles en cours après la dernière carte tirée, dans l'ordre de pose. Celles encore actives en fin de partie y restent. */
    val activeRules: List<ActiveRule> get() = rules.map { ActiveRule(it, it.lastCard - drawn) }

    /** Tire la carte suivante, ou null si la partie est finie (appel répété sans effet). */
    fun next(): DrawnCard? {
        if (isOver) return null
        val card = deck[drawn++]
        val expired = rules.filter { it.lastCard < drawn }
        rules.removeAll(expired)
        val cited = players.names.shuffled(random).take(card.requiredPlayers)
        val sips = if (SIPS_TAG in card.text) random.nextInt(difficulty.sips.first, difficulty.sips.last + 1) else null
        val text = render(card.text, cited, sips)
        val rule = card.durationCards?.let { Rule(card, text, cited, sips, postedAt = drawn) }?.also { rules += it }
        return DrawnCard(card, text, cited, sips, rule, expired)
    }

    fun score(player: String): Int = scores[player] ?: throw IllegalArgumentException("Joueur inconnu : $player")

    /** Ajoute [delta] gorgées bues (négatif pour corriger) ; le score ne descend pas sous 0. */
    fun addSips(player: String, delta: Int) {
        scores[player] = (score(player) + delta).coerceAtLeast(0)
    }

    /** Classement par gorgées bues, décroissant ; à égalité, ordre de saisie. */
    fun results(): List<PlayerResult> =
        scores.entries
            .sortedByDescending { it.value }
            .map { PlayerResult(it.key, it.value, toDistribute(it.value)) }

    companion object {
        const val DEFAULT_MAX_CARDS = 50
        const val DISTRIBUTE_PERCENT = 20

        /** Gorgées à distribuer : 20 % des gorgées bues, arrondi au supérieur. */
        fun toDistribute(sipsDrunk: Int): Int = (sipsDrunk * DISTRIBUTE_PERCENT + 99) / 100

        /** Remplace les marqueurs dans le texte de la carte seulement, jamais dans les noms insérés. */
        internal fun render(text: String, cited: List<String>, sips: Int?): String {
            val parts = text.split(PLAYER_TAG)
            check(parts.size - 1 == cited.size) { "Nombre de joueurs incohérent" }
            return buildString {
                parts.forEachIndexed { i, part ->
                    append(if (sips == null) part else part.replace(SIPS_TAG, sips.toString()))
                    if (i < cited.size) append(cited[i])
                }
            }
        }
    }
}
