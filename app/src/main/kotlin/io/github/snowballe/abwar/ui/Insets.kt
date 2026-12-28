package io.github.snowballe.abwar.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection

/**
 * Marge des [sides] de [insets] (barres système et encoche, sans le clavier), lue à la composition.
 * Avec `configChanges`, `windowInsetsPadding` garde après une rotation les marges de l'orientation
 * précédente (l'encoche du paysage en portrait). Les marges sont consommées : un `imePadding()`
 * plus bas n'ajoute que ce que le clavier couvre en plus.
 */
@Composable
internal fun Modifier.safePadding(
    sides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical,
    insets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
): Modifier {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val only = insets.only(sides)
    val values = with(density) {
        PaddingValues.Absolute(
            left = only.getLeft(density, direction).toDp(),
            top = only.getTop(density).toDp(),
            right = only.getRight(density, direction).toDp(),
            bottom = only.getBottom(density).toDp(),
        )
    }
    return padding(values).consumeWindowInsets(values)
}
