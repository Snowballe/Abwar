package io.github.snowballe.abwar

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.snowballe.abwar.ui.AbwarTheme
import io.github.snowballe.abwar.ui.CardsScreen
import io.github.snowballe.abwar.ui.DifficultyScreen
import io.github.snowballe.abwar.ui.EndScreen
import io.github.snowballe.abwar.ui.GameScreen
import io.github.snowballe.abwar.ui.SetupScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AbwarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Recréée (savedInstanceState non null) ou relancée depuis les récents : l'intent a déjà été traité.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) receive(intent)
        setContent {
            AbwarTheme {
                BackHandler(enabled = viewModel.screen in BACK_TO_SETUP) {
                    viewModel.back()
                }
                when (viewModel.screen) {
                    Screen.SETUP -> SetupScreen(viewModel)
                    Screen.DIFFICULTY -> DifficultyScreen(viewModel)
                    Screen.GAME -> GameScreen(viewModel)
                    Screen.END -> EndScreen(viewModel)
                    Screen.CARDS -> CardsScreen(viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    /** Texte reçu par le menu Partager : ouvre l'import de « Mes cartes ». */
    private fun receive(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("text/") != true) return
        intent.getStringExtra(Intent.EXTRA_TEXT)?.let(viewModel::receiveShared)
    }

    private companion object {
        /** Écrans d'où la touche retour ramène à l'accueil (le jeu demande une confirmation). */
        val BACK_TO_SETUP = setOf(Screen.DIFFICULTY, Screen.END, Screen.CARDS)
    }
}
