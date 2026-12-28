package io.github.snowballe.abwar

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

    private companion object {
        /** Écrans d'où la touche retour ramène à l'accueil (le jeu demande une confirmation). */
        val BACK_TO_SETUP = setOf(Screen.DIFFICULTY, Screen.END, Screen.CARDS)
    }
}
