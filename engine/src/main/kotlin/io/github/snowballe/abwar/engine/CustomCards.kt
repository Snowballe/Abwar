package io.github.snowballe.abwar.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Carte écrite par un joueur dans l'appli, avant de devenir une [Card]. */
@Serializable
data class CardDraft(val text: String, val durationCards: Int? = null)

/** Raison pour laquelle un brouillon ne peut pas devenir une carte. */
sealed interface DraftError {
    data object Empty : DraftError
    data class TooLong(val max: Int) : DraftError
    data class TooManyPlayers(val max: Int) : DraftError

    /** Marqueur mal écrit, par exemple `%plr` ou `$gog`. */
    data class MalformedTag(val fragment: String) : DraftError
    data class BadDuration(val min: Int, val max: Int) : DraftError
}

object CardRules {
    const val MAX_LENGTH = 280
    const val MAX_PLAYERS = 3
    val DURATION_RANGE = 1..20

    /** `%plr`, `$gog`, `plr%`… mais pas « pédagogue » : un `%` ou un `$` doit toucher le mot. */
    private val malformed = Regex("""[%$](?:plr|gog)[%$]?|(?:plr|gog)[%$]""", RegexOption.IGNORE_CASE)

    /** Première erreur du brouillon, ou null s'il peut devenir une carte. */
    fun validate(draft: CardDraft): DraftError? {
        val text = draft.text.trim()
        if (text.isEmpty()) return DraftError.Empty
        if (text.length > MAX_LENGTH) return DraftError.TooLong(MAX_LENGTH)
        val leftover = text.replace(PLAYER_TAG, " ").replace(SIPS_TAG, " ")
        malformed.find(leftover)?.let { return DraftError.MalformedTag(it.value) }
        if (text.occurrences(PLAYER_TAG) > MAX_PLAYERS) return DraftError.TooManyPlayers(MAX_PLAYERS)
        val duration = draft.durationCards
        if (duration != null && duration !in DURATION_RANGE) {
            return DraftError.BadDuration(DURATION_RANGE.first, DURATION_RANGE.last)
        }
        return null
    }

    /**
     * Texte tel qu'il s'affichera en partie, avec [players] dans l'ordre des `%plr%`
     * (« Joueur 1 », « Joueur 2 »… s'il en manque) et [sips] pour chaque `%gog%`.
     */
    fun preview(draft: CardDraft, players: List<String>, sips: Int): String {
        val text = draft.text.trim()
        val needed = text.occurrences(PLAYER_TAG)
        val cited = List(needed) { i -> players.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Joueur ${i + 1}" }
        return GameEngine.render(text, cited, if (SIPS_TAG in text) sips else null)
    }
}

/** Paquet de cartes perso : conversion en cartes de jeu et format de partage. */
object CustomDeck {
    /** Les cartes perso prennent des ids à partir d'ici, loin des cartes officielles. */
    const val FIRST_ID = 100_000
    private const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val abwar: Int, val cards: List<CardDraft>)

    private val json = Json { ignoreUnknownKeys = true }

    /** Cartes de jeu, ids [FIRST_ID] + rang, texte sans espaces de bord. */
    fun toCards(drafts: List<CardDraft>): List<Card> =
        drafts.mapIndexed { i, d -> Card(FIRST_ID + i, d.text.trim(), durationCards = d.durationCards) }

    fun encode(drafts: List<CardDraft>): String = json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, drafts))

    /**
     * Relit un paquet partagé. Tolère du texte autour du JSON (message collé depuis une messagerie).
     * Les brouillons invalides sont gardés tels quels : l'appli les montre en erreur.
     * @throws IllegalArgumentException si aucun paquet n'est lisible dans [text].
     */
    fun decode(text: String): List<CardDraft> {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        require(start in 0..<end) { "Aucun paquet de cartes trouvé" }
        val envelope = try {
            json.decodeFromString(Envelope.serializer(), text.substring(start, end + 1))
        } catch (e: SerializationException) {
            throw IllegalArgumentException("Paquet de cartes illisible", e)
        }
        require(envelope.abwar <= FORMAT_VERSION) { "Paquet d'une version plus récente de l'appli" }
        return envelope.cards
    }
}
