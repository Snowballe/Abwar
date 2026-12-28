package io.github.snowballe.abwar

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.snowballe.abwar.engine.ActiveRule
import io.github.snowballe.abwar.engine.Card
import io.github.snowballe.abwar.engine.CardDraft
import io.github.snowballe.abwar.engine.CardLoader
import io.github.snowballe.abwar.engine.CardRules
import io.github.snowballe.abwar.engine.CustomDeck
import io.github.snowballe.abwar.engine.Difficulty
import io.github.snowballe.abwar.engine.DrawnCard
import io.github.snowballe.abwar.engine.GameEngine
import io.github.snowballe.abwar.engine.GameLength
import io.github.snowballe.abwar.engine.GameState
import io.github.snowballe.abwar.engine.PlayerResult
import io.github.snowballe.abwar.engine.Players
import io.github.snowballe.abwar.engine.PlayersError
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.random.Random

enum class Screen { SETUP, DIFFICULTY, GAME, END, CARDS }

/** Bilan d'un import : cartes ajoutées, dont celles à corriger, et doublons ignorés. */
data class ImportResult(val added: Int, val invalid: Int, val duplicates: Int)

/**
 * État de l'appli. Survit à la mort du processus : la partie en cours est sauvegardée par
 * [GameEngine.snapshot] dans le [SavedStateHandle] après chaque changement, et reprise avec
 * [GameEngine.restore].
 */
class AbwarViewModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    /** Lu et parsé hors du thread UI dès la création ; [officialCards] n'attend que si on démarre avant la fin. */
    private val officialCardsLoad: Deferred<List<Card>> = viewModelScope.async(Dispatchers.IO) {
        application.assets.open("questions.json").bufferedReader().use { CardLoader.parse(it.readText()) }
    }

    private val officialCards: List<Card> get() = runBlocking { officialCardsLoad.await() }

    var screen by mutableStateOf(Screen.SETUP)
        private set

    /** Noms saisis sur l'accueil, y compris les champs encore vides. */
    val playerNames = mutableStateListOf<String>()

    var playersError by mutableStateOf<PlayersError?>(null)
        private set

    private var players: Players? = null
    private var engine: GameEngine? = null

    /** Durée choisie sur l'écran difficulté. */
    var gameLength by mutableStateOf(GameLength.NORMAL)
        private set

    /** Joueurs présents dans la partie, dans l'ordre d'arrivée. */
    var playerOrder by mutableStateOf<List<String>>(emptyList())
        private set

    var card by mutableStateOf<DrawnCard?>(null)
        private set

    var activeRules by mutableStateOf<List<ActiveRule>>(emptyList())
        private set

    /** Rang de la carte affichée, à partir de 1. */
    var cardNumber by mutableIntStateOf(0)
        private set

    /** Cartes de la partie, ou null si elle est sans fin. */
    var totalCards by mutableStateOf<Int?>(null)
        private set

    val scores = mutableStateMapOf<String, Int>()

    var results by mutableStateOf<List<PlayerResult>>(emptyList())
        private set

    /** Texte reçu par le menu Partager, en attente de confirmation dans « Mes cartes ». */
    var pendingImport by mutableStateOf<String?>(null)
        private set

    private var lastNextAt = 0L

    private val customStore = CustomCardsStore(File(application.filesDir, CustomCardsStore.FILE_NAME))
    private val recentStore = RecentCardsStore(File(application.filesDir, RecentCardsStore.FILE_NAME))

    /** Cartes perso, y compris celles à corriger (elles ne sont pas jouées). */
    val customCards = mutableStateListOf<CardDraft>()

    /** Vrai si le fichier des cartes perso était illisible au démarrage (il a été mis de côté). */
    var customCardsLost by mutableStateOf(false)
        private set

    /** Nombre de cartes perso qui seront jouées. */
    val playableCustomCount: Int get() = customCards.count { CardRules.validate(it) == null }

    val isEndless: Boolean get() = totalCards == null

    init {
        customStore.load().let { loaded ->
            customCards += loaded.drafts
            customCardsLost = loaded.brokenFileKept
        }
        playerNames += saved.get<ArrayList<String>>(KEY_NAMES) ?: ArrayList(List(Players.MIN_PLAYERS) { "" })
        saved.get<ArrayList<String>>(KEY_PLAYERS)?.let { players = Players.of(it) }
        saved.get<String>(KEY_LENGTH)?.let { gameLength = GameLength.valueOf(it) }
        pendingImport = saved.get<String>(KEY_PENDING_IMPORT)
        screen = saved.get<String>(KEY_SCREEN)?.let(Screen::valueOf) ?: Screen.SETUP
        if (screen == Screen.GAME || screen == Screen.END) restoreGame()
    }

    fun renamePlayer(index: Int, name: String) {
        playerNames[index] = name
        playersError = null
        saveNames()
    }

    fun addPlayer() {
        playerNames += ""
        saveNames()
    }

    fun removePlayer(index: Int) {
        playerNames.removeAt(index)
        playersError = null
        saveNames()
    }

    /** Valide les joueurs et passe au choix de la difficulté. Les champs vides sont ignorés. */
    fun confirmPlayers(): Boolean {
        val names = playerNames.filter { it.isNotBlank() }
        playersError = Players.validate(names)
        if (playersError != null) return false
        players = Players.of(names)
        saved[KEY_PLAYERS] = ArrayList(names.map { it.trim() })
        go(Screen.DIFFICULTY)
        return true
    }

    fun chooseLength(length: GameLength) {
        gameLength = length
        saved[KEY_LENGTH] = length.name
    }

    fun startGame(difficulty: Difficulty) {
        if (screen != Screen.DIFFICULTY) return
        val players = checkNotNull(players)
        val engine = GameEngine(
            allCards(), players, difficulty, Random.Default,
            maxCards = gameLength.cards,
            recentlySeen = recentStore.recentlySeen(),
        )
        attach(engine)
        go(Screen.GAME)
        // Pas de carte tirée : l'écran « Tout le monde est prêt ? » rallie la table avant la première.
        persist()
    }

    /**
     * Carte suivante, ou fin de partie. Sans effet une fois la partie finie, et un second tap
     * trop rapproché est ignoré pour ne pas sauter une carte que personne n'a lue.
     */
    fun nextCard(force: Boolean = false) {
        val engine = engine ?: return
        if (screen != Screen.GAME) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastNextAt < DOUBLE_TAP_MS) return
        lastNextAt = now
        val next = engine.next()
        if (next == null) finish(engine) else refresh(engine)
        persist()
    }

    fun addSips(player: String, delta: Int) {
        val engine = engine ?: return
        engine.addSips(player, delta)
        scores[player] = engine.score(player)
        persist()
    }

    /** Un joueur arrive en cours de partie. Renvoie l'erreur à afficher, ou null. */
    fun joinGame(name: String): PlayersError? {
        val engine = engine ?: return null
        engine.addPlayer(name)?.let { return it }
        refresh(engine)
        persist()
        return null
    }

    /** Un joueur part : il disparaît des scores mais reste au classement final. */
    fun leaveGame(name: String): PlayersError? {
        val engine = engine ?: return null
        engine.removePlayer(name)?.let { return it }
        refresh(engine)
        persist()
        return null
    }

    /** Partie sans fin : la croix mène au classement. */
    fun endGame() {
        engine?.let(::finish)
        persist()
    }

    fun quitGame() {
        engine?.let { recentStore.record(it.drawnCardIds()) }
        engine = null
        card = null
        saved[KEY_STATE] = null
        go(Screen.SETUP)
    }

    fun replay() = go(Screen.DIFFICULTY)

    fun changePlayers() = go(Screen.SETUP)

    fun back() {
        if (screen == Screen.DIFFICULTY || screen == Screen.END || screen == Screen.CARDS) go(Screen.SETUP)
    }

    /** « Mes cartes », accessible seulement depuis l'accueil : le paquet ne change jamais en cours de partie. */
    fun openCards() {
        if (screen == Screen.SETUP) go(Screen.CARDS)
    }

    /**
     * Texte reçu par le menu Partager. Ouvre « Mes cartes » avec la confirmation d'import ;
     * en pleine partie, il attend qu'on revienne à l'accueil.
     */
    fun receiveShared(text: String) {
        if (text.isBlank()) return
        pendingImport = text
        saved[KEY_PENDING_IMPORT] = text
        if (screen == Screen.SETUP || screen == Screen.DIFFICULTY || screen == Screen.END) go(Screen.CARDS)
    }

    fun clearPendingImport() {
        pendingImport = null
        saved[KEY_PENDING_IMPORT] = null
    }

    /** Ajoute ([index] null) ou remplace une carte perso. Refusée si elle est invalide. */
    fun saveCard(index: Int?, draft: CardDraft): Boolean {
        val clean = draft.copy(text = draft.text.trim())
        if (CardRules.validate(clean) != null) return false
        if (index == null) customCards += clean else customCards[index] = clean
        persistCustomCards()
        return true
    }

    /** Supprime une carte perso et la renvoie, pour pouvoir l'annuler avec [restoreCard]. */
    fun deleteCard(index: Int): CardDraft {
        val removed = customCards.removeAt(index)
        persistCustomCards()
        return removed
    }

    fun restoreCard(index: Int, draft: CardDraft) {
        customCards.add(index.coerceAtMost(customCards.size), draft)
        persistCustomCards()
    }

    /** Ajoute les cartes d'un texte partagé, sans les doublons exacts. Null si le texte est illisible. */
    fun importCards(text: String): ImportResult? {
        val incoming = try {
            CustomDeck.decode(text)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val known = customCards.map { it.copy(text = it.text.trim()) }.toMutableSet()
        var added = 0
        var invalid = 0
        incoming.forEach { raw ->
            val draft = raw.copy(text = raw.text.trim())
            if (known.add(draft)) {
                customCards += draft
                added++
                if (CardRules.validate(draft) != null) invalid++
            }
        }
        if (added > 0) persistCustomCards()
        return ImportResult(added, invalid, incoming.size - added)
    }

    /** Message à partager : [intro], puis le paquet. */
    fun shareText(intro: String): String = intro + "\n\n" + CustomDeck.encode(customCards)

    private fun persistCustomCards() {
        customStore.save(customCards.toList())
        customCardsLost = false
    }

    private fun playableCustomCards(): List<CardDraft> = customCards.filter { CardRules.validate(it) == null }

    private fun allCards(): List<Card> = officialCards + CustomDeck.toCards(playableCustomCards())

    private fun go(target: Screen) {
        screen = target
        saved[KEY_SCREEN] = target.name
        if (target == Screen.SETUP && pendingImport != null) go(Screen.CARDS)
    }

    private fun saveNames() {
        saved[KEY_NAMES] = ArrayList(playerNames)
    }

    private fun attach(engine: GameEngine) {
        this.engine = engine
        scores.clear()
        refresh(engine)
    }

    /** Recopie l'état du moteur dans l'état observé par l'interface. */
    private fun refresh(engine: GameEngine) {
        card = engine.current
        cardNumber = engine.cardsDrawn
        totalCards = engine.totalCards
        activeRules = engine.activeRules
        playerOrder = engine.players
        engine.results().forEach { scores[it.name] = it.sipsDrunk }
    }

    private fun finish(engine: GameEngine) {
        recentStore.record(engine.drawnCardIds())
        results = engine.results()
        // « Rejouer » et « Changer les joueurs » repartent des joueurs présents en fin de partie.
        players = Players.of(engine.players)
        saved[KEY_PLAYERS] = ArrayList(engine.players)
        playerNames.clear()
        playerNames += engine.players
        saveNames()
        go(Screen.END)
    }

    private fun persist() {
        saved[KEY_STATE] = engine?.let { json.encodeToString(GameState.serializer(), it.snapshot()) }
    }

    /** Reprend la partie sauvegardée ; sans sauvegarde lisible, retour à l'accueil. */
    private fun restoreGame() {
        val state = saved.get<String>(KEY_STATE)?.let {
            try {
                json.decodeFromString(GameState.serializer(), it)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        if (state == null) {
            go(Screen.SETUP)
            return
        }
        val engine = GameEngine.restore(state, allCards(), Random.Default)
        attach(engine)
        if (screen == Screen.END) results = engine.results()
    }

    private companion object {
        const val DOUBLE_TAP_MS = 300L
        const val KEY_SCREEN = "screen"
        const val KEY_NAMES = "names"
        const val KEY_PLAYERS = "players"
        const val KEY_LENGTH = "length"
        const val KEY_STATE = "game_state"
        const val KEY_PENDING_IMPORT = "pending_import"
        val json = Json { ignoreUnknownKeys = true }
    }
}
