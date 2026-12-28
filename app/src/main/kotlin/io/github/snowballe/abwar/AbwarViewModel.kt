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
import io.github.snowballe.abwar.engine.PlayerResult
import io.github.snowballe.abwar.engine.Players
import io.github.snowballe.abwar.engine.PlayersError
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random

enum class Screen { SETUP, DIFFICULTY, GAME, END, CARDS }

/** Bilan d'un import : cartes ajoutées, dont celles à corriger, et doublons ignorés. */
data class ImportResult(val added: Int, val invalid: Int, val duplicates: Int)

/**
 * État de l'appli. Survit aux rotations (l'écran de jeu passe en paysage) et à la mort du
 * processus : la partie est rejouée à l'identique depuis sa graine et le nombre de cartes tirées.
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

    /** Joueurs de la partie, dans l'ordre de saisie. */
    var playerOrder by mutableStateOf<List<String>>(emptyList())
        private set

    var card by mutableStateOf<DrawnCard?>(null)
        private set

    var activeRules by mutableStateOf<List<ActiveRule>>(emptyList())
        private set

    /** Rang de la carte affichée, à partir de 1. */
    var cardNumber by mutableIntStateOf(0)
        private set

    var deckSize by mutableIntStateOf(0)
        private set

    val scores = mutableStateMapOf<String, Int>()

    var results by mutableStateOf<List<PlayerResult>>(emptyList())
        private set

    private var lastNextAt = 0L

    private val customStore = CustomCardsStore(File(application.filesDir, CustomCardsStore.FILE_NAME))

    /** Cartes perso, y compris celles à corriger (elles ne sont pas jouées). */
    val customCards = mutableStateListOf<CardDraft>()

    /** Vrai si le fichier des cartes perso était illisible au démarrage (il a été mis de côté). */
    var customCardsLost by mutableStateOf(false)
        private set

    /** Nombre de cartes perso qui seront jouées. */
    val playableCustomCount: Int get() = customCards.count { CardRules.validate(it) == null }

    init {
        customStore.load().let { loaded ->
            customCards += loaded.drafts
            customCardsLost = loaded.brokenFileKept
        }
        playerNames += saved.get<ArrayList<String>>(KEY_NAMES) ?: arrayListOf("", "")
        saved.get<ArrayList<String>>(KEY_PLAYERS)?.let { players = Players.of(it) }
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

    fun startGame(difficulty: Difficulty) {
        if (screen != Screen.DIFFICULTY) return
        val seed = Random.nextLong()
        val custom = playableCustomCards()
        saved[KEY_DIFFICULTY] = difficulty.name
        saved[KEY_SEED] = seed
        saved[KEY_DRAWN] = 0
        saved[KEY_SCORES] = null
        saved[KEY_CUSTOM] = CustomDeck.encode(custom).hashCode()
        createEngine(difficulty, seed, custom)
        go(Screen.GAME)
        nextCard(force = true)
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
        show(engine.next(), engine)
        saved[KEY_DRAWN] = engine.cardsDrawn
    }

    fun addSips(player: String, delta: Int) {
        val engine = engine ?: return
        engine.addSips(player, delta)
        scores[player] = engine.score(player)
        saved[KEY_SCORES] = playerOrder.map { scores[it] ?: 0 }.toIntArray()
    }

    fun quitGame() {
        engine = null
        card = null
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

    private fun go(target: Screen) {
        screen = target
        saved[KEY_SCREEN] = target.name
    }

    private fun saveNames() {
        saved[KEY_NAMES] = ArrayList(playerNames)
    }

    private fun createEngine(difficulty: Difficulty, seed: Long, custom: List<CardDraft>): GameEngine {
        val players = checkNotNull(players)
        val engine = GameEngine(officialCards + CustomDeck.toCards(custom), players, difficulty, Random(seed))
        this.engine = engine
        playerOrder = players.names
        deckSize = engine.deckSize
        cardNumber = 0
        activeRules = emptyList()
        scores.clear()
        players.names.forEach { scores[it] = 0 }
        return engine
    }

    /**
     * Rejoue la partie sauvegardée : même graine, mêmes cartes perso, même nombre de tirages, mêmes scores.
     * Si les cartes perso relues ne sont plus celles du début de partie, le rejeu serait faux : retour à l'accueil.
     */
    private fun restoreGame() {
        val difficulty = saved.get<String>(KEY_DIFFICULTY)?.let(Difficulty::valueOf)
        val seed = saved.get<Long>(KEY_SEED)
        val custom = playableCustomCards()
        if (players == null || difficulty == null || seed == null ||
            saved.get<Int>(KEY_CUSTOM) != CustomDeck.encode(custom).hashCode()
        ) {
            go(Screen.SETUP)
            return
        }
        val engine = createEngine(difficulty, seed, custom)
        val savedScores = saved.get<IntArray>(KEY_SCORES)
        playerOrder.forEachIndexed { i, name -> engine.addSips(name, savedScores?.getOrNull(i) ?: 0) }
        playerOrder.forEach { scores[it] = engine.score(it) }
        var last: DrawnCard? = null
        repeat(saved.get<Int>(KEY_DRAWN) ?: 0) { last = engine.next() ?: last }
        if (screen == Screen.GAME) show(last ?: engine.next(), engine) else results = engine.results()
    }

    private fun show(next: DrawnCard?, engine: GameEngine) {
        if (next == null) {
            results = engine.results()
            go(Screen.END)
        } else {
            card = next
            cardNumber = engine.cardsDrawn
            activeRules = engine.activeRules
        }
    }

    private companion object {
        const val DOUBLE_TAP_MS = 300L
        const val KEY_SCREEN = "screen"
        const val KEY_NAMES = "names"
        const val KEY_PLAYERS = "players"
        const val KEY_DIFFICULTY = "difficulty"
        const val KEY_SEED = "seed"
        const val KEY_DRAWN = "drawn"
        const val KEY_SCORES = "scores"
        const val KEY_CUSTOM = "custom_cards_hash"
    }
}
