package io.github.snowballe.abwar.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AbwarColors {
    /** Vert de la marque, pour du texte ou un accent sur fond sombre. */
    val Green = Color(0xFF00CC83)

    /** Verts assez foncés pour du texte blanc (contraste ≥ 4,5:1). */
    val GreenDark = Color(0xFF00845A)
    val GreenDeep = Color(0xFF00754C)
    val Navy = Color(0xFF022B3A)
    val Red = Color(0xFFDC2626)

    /** Fonds qui tournent d'une carte à l'autre, tous lisibles en blanc (contraste ≥ 4,5:1). */
    val cardBackgrounds = listOf(
        Color(0xFFB5524F),
        Color(0xFF00845A),
        Color(0xFF4A787E),
        Navy,
    )

    /** Teinte de chaque niveau, lisible sur les cartes sombres de l'écran de difficulté (contraste ≥ 4,5:1). */
    val difficultyTints = listOf(Color(0xFF10B981), Color(0xFFFF6B35), Color(0xFFF87171))

    /** Fond translucide des panneaux posés sur une image ou une couleur. */
    val Scrim = Color.Black.copy(alpha = 0.35f)
}

private val colorScheme = lightColorScheme(
    primary = AbwarColors.GreenDark,
    onPrimary = Color.White,
    secondary = AbwarColors.Navy,
    onSecondary = Color.White,
    error = AbwarColors.Red,
)

/** Thème clair unique : chaque écran pose ses propres fonds. */
@Composable
fun AbwarTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, content = content)
}
