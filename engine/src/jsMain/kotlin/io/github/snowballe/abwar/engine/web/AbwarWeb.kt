@file:OptIn(ExperimentalJsExport::class)

package io.github.snowballe.abwar.engine.web

import io.github.snowballe.abwar.engine.CardDraft
import io.github.snowballe.abwar.engine.CardLoader
import io.github.snowballe.abwar.engine.CardRules
import io.github.snowballe.abwar.engine.CustomDeck
import io.github.snowballe.abwar.engine.Difficulty
import io.github.snowballe.abwar.engine.DraftError
import io.github.snowballe.abwar.engine.DrawnCard
import io.github.snowballe.abwar.engine.GameEngine
import io.github.snowballe.abwar.engine.GameLength
import io.github.snowballe.abwar.engine.GameState
import io.github.snowballe.abwar.engine.Players
import io.github.snowballe.abwar.engine.PlayersError
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/*
 * Façade JavaScript du moteur, pour la version web. Les échanges se font en JSON (chaînes) :
 * la page n'a pas à connaître les classes Kotlin. Formats décrits par les classes @Serializable plus bas.
 */

private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

/** Point d'entrée : validation des joueurs et des cartes perso, création et reprise de partie. */
@JsExport
object AbwarWeb {
    /** Erreur sur la liste de noms ([ErrorView] en JSON), ou null si elle est valide. */
    fun validatePlayers(names: Array<String>): String? = Players.validate(names.toList())?.let { json.encodeToString(ErrorView.serializer(), it.view()) }

    /** Erreur d'une carte perso ([ErrorView] en JSON), ou null si elle est jouable. */
    fun validateDraft(text: String, durationCards: Int): String? =
        CardRules.validate(CardDraft(text, durationCards.takeIf { it > 0 }))?.let { json.encodeToString(ErrorView.serializer(), it.view()) }

    /** Aperçu d'une carte perso avec des prénoms et un nombre de gorgées d'exemple. */
    fun previewDraft(text: String, players: Array<String>, sips: Int): String = CardRules.preview(CardDraft(text), players.toList(), sips)

    /** Message de partage des cartes perso ([customJson] : tableau de [CardDraft]). */
    fun encodeCustom(customJson: String): String = CustomDeck.encode(drafts(customJson))

    /** Cartes lues dans un message reçu, en tableau JSON de [CardDraft] ; lève une erreur si le message est illisible. */
    fun decodeCustom(message: String): String = json.encodeToString(DraftsSerializer, CustomDeck.decode(message))

    /**
     * Nouvelle partie. [questionsJson] : contenu de questions.json ; [customJson] : tableau de [CardDraft] (cartes perso,
     * les invalides sont ignorées) ; [difficulty] : EASY, MEDIUM ou HARD ; [length] : SHORT, NORMAL ou ENDLESS.
     */
    fun newGame(questionsJson: String, customJson: String, players: Array<String>, difficulty: String, length: String, recentIds: Array<Int>): WebGame =
        WebGame(
            GameEngine(
                cards(questionsJson, customJson),
                Players.of(players.toList()),
                Difficulty.valueOf(difficulty),
                Random.Default,
                maxCards = GameLength.valueOf(length).cards,
                recentlySeen = recentIds.toSet(),
            ),
        )

    /** Reprend une partie sauvegardée par [WebGame.snapshot]. */
    fun restore(stateJson: String, questionsJson: String, customJson: String): WebGame =
        WebGame(GameEngine.restore(json.decodeFromString(GameState.serializer(), stateJson), cards(questionsJson, customJson), Random.Default))

    private fun cards(questionsJson: String, customJson: String) =
        CardLoader.parse(questionsJson) + CustomDeck.toCards(drafts(customJson).filter { CardRules.validate(it) == null })

    private fun drafts(customJson: String): List<CardDraft> = if (customJson.isBlank()) emptyList() else json.decodeFromString(DraftsSerializer, customJson)
}

/** Une partie en cours. Toutes les vues sont des chaînes JSON. */
@JsExport
class WebGame internal constructor(private val engine: GameEngine) {
    /** Tire la carte suivante ; renvoie [CardView] en JSON, ou null si la partie est finie. */
    fun next(): String? = engine.next()?.let { json.encodeToString(CardView.serializer(), it.view()) }

    /** Carte affichée ([CardView]), ou null avant la première carte (écran « Tout le monde est prêt ? »). */
    fun current(): String? = engine.current?.let { json.encodeToString(CardView.serializer(), it.view()) }

    /** État à afficher : [GameView] en JSON. */
    fun view(): String = json.encodeToString(
        GameView.serializer(),
        GameView(
            cardNumber = engine.cardsDrawn,
            totalCards = engine.totalCards,
            isOver = engine.isOver,
            difficulty = engine.difficulty.name,
            players = engine.players.map { ScoreView(it, engine.score(it)) },
            rules = engine.activeRules.map { RuleView(it.rule.text, it.remainingCards, it.rule.postedAt) },
        ),
    )

    fun addSips(player: String, delta: Int) = engine.addSips(player, delta)

    /** Erreur ([ErrorView] en JSON) ou null. */
    fun addPlayer(name: String): String? = engine.addPlayer(name)?.let { json.encodeToString(ErrorView.serializer(), it.view()) }

    /** Erreur ([ErrorView] en JSON) ou null. */
    fun removePlayer(name: String): String? = engine.removePlayer(name)?.let { json.encodeToString(ErrorView.serializer(), it.view()) }

    /** Classement final : tableau de [ResultView] en JSON. */
    fun results(): String = json.encodeToString(ResultsSerializer, engine.results().map { ResultView(it.name, it.sipsDrunk, it.toDistribute) })

    /** Ids des cartes tirées, à passer en recentIds de la partie suivante. */
    fun drawnCardIds(): Array<Int> = engine.drawnCardIds().toTypedArray()

    /** Sauvegarde complète (JSON), pour [AbwarWeb.restore]. */
    fun snapshot(): String = json.encodeToString(GameState.serializer(), engine.snapshot())
}

@Serializable
data class CardView(
    val id: Int,
    val text: String,
    val players: List<String>,
    /** Gorgées proposées au score en un tap (celles de la carte, ou 15 pour un cul sec), ou null. */
    val countedSips: Int?,
    val backgroundColor: String?,
    val backgroundAsset: String?,
    val postsRule: Boolean,
    /** Textes des règles qui prennent fin avec cette carte. */
    val expiredRules: List<String>,
)

@Serializable
data class GameView(
    val cardNumber: Int,
    /** null : partie sans fin. */
    val totalCards: Int?,
    val isOver: Boolean,
    val difficulty: String,
    val players: List<ScoreView>,
    val rules: List<RuleView>,
)

@Serializable
data class ScoreView(val name: String, val sips: Int)

/** [remainingCards] : 0 si la carte affichée est la dernière sous la règle. */
@Serializable
data class RuleView(val text: String, val remainingCards: Int, val postedAt: Int)

@Serializable
data class ResultView(val name: String, val sipsDrunk: Int, val toDistribute: Int)

/**
 * Erreur : [type] parmi EmptyName, Duplicate (avec [name]), TooFew (avec [min]) pour les joueurs ;
 * Empty, TooLong (avec [max]), TooManyPlayers (avec [max]), MalformedTag (avec [fragment]), BadDuration (avec [min], [max]) pour les cartes.
 */
@Serializable
data class ErrorView(val type: String, val name: String? = null, val min: Int? = null, val max: Int? = null, val fragment: String? = null)

private val DraftsSerializer = kotlinx.serialization.builtins.ListSerializer(CardDraft.serializer())
private val ResultsSerializer = kotlinx.serialization.builtins.ListSerializer(ResultView.serializer())

private fun DrawnCard.view() = CardView(
    card.id, text, players, countedSips, card.backgroundColor, card.backgroundAsset, rule != null, expiredRules.map { it.text },
)

private fun PlayersError.view() = when (this) {
    PlayersError.EmptyName -> ErrorView("EmptyName")
    is PlayersError.Duplicate -> ErrorView("Duplicate", name = name)
    is PlayersError.TooFew -> ErrorView("TooFew", min = min)
}

private fun DraftError.view() = when (this) {
    DraftError.Empty -> ErrorView("Empty")
    is DraftError.TooLong -> ErrorView("TooLong", max = max)
    is DraftError.TooManyPlayers -> ErrorView("TooManyPlayers", max = max)
    is DraftError.MalformedTag -> ErrorView("MalformedTag", fragment = fragment)
    is DraftError.BadDuration -> ErrorView("BadDuration", min = min, max = max)
}
