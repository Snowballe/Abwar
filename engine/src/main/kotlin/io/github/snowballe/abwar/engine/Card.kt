package io.github.snowballe.abwar.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Marqueurs reconnus dans le texte d'une carte. */
const val PLAYER_TAG = "%plr%"
const val SIPS_TAG = "%gog%"

/** Une carte, au schéma de `questions.json`. */
@Serializable
data class Card(
    val id: Int,
    @SerialName("question") val text: String,
    val backgroundColor: String? = null,
    val backgroundAsset: String? = null,
    /** Si non null, la carte pose une règle valable pour les [durationCards] cartes suivantes. */
    val durationCards: Int? = null,
    /** Difficulté à partir de laquelle la carte peut sortir ; null : toutes. */
    val minDifficulty: Difficulty? = null,
) {
    init {
        require(durationCards == null || durationCards > 0) { "Carte $id : durationCards doit être positif" }
    }

    fun playableAt(difficulty: Difficulty): Boolean = minDifficulty == null || difficulty >= minDifficulty

    /** Nombre de joueurs distincts que la carte cite (un par `%plr%`). */
    val requiredPlayers: Int
        get() = text.occurrences(PLAYER_TAG)
}

/** Occurrences sans chevauchement, comme le découpage fait au rendu. */
internal fun String.occurrences(tag: String): Int = split(tag).size - 1

object CardLoader {
    private val json = Json { ignoreUnknownKeys = true }

    /** Lit un tableau de cartes. Refuse les ids en double. */
    fun parse(jsonText: String): List<Card> {
        val cards = json.decodeFromString<List<Card>>(jsonText)
        val duplicates = cards.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(duplicates.isEmpty()) { "Ids de carte en double : $duplicates" }
        return cards
    }
}
