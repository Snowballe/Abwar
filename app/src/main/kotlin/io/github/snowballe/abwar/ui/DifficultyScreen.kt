package io.github.snowballe.abwar.ui

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.Difficulty
import io.github.snowballe.abwar.engine.GameLength
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Level(val difficulty: Difficulty, @StringRes val text: Int, @DrawableRes val image: Int, val tint: Color)

private val levels = listOf(
    Level(Difficulty.EASY, R.string.difficulty_easy, R.drawable.difficulty_easy, AbwarColors.difficultyTints[0]),
    Level(Difficulty.MEDIUM, R.string.difficulty_medium, R.drawable.difficulty_medium, AbwarColors.difficultyTints[1]),
    Level(Difficulty.HARD, R.string.difficulty_hard, R.drawable.difficulty_hard, AbwarColors.difficultyTints[2]),
)

/** Fond des cartes et du titre, assez sombre pour le texte blanc et les teintes sur toute l'image. */
private val CardScrim = Color.Black.copy(alpha = 0.55f)

@Composable
fun DifficultyScreen(viewModel: AbwarViewModel) {
    Box(Modifier.fillMaxSize().background(AbwarColors.Navy)) {
        // 1053 × 1600 px : décodé hors du thread UI, sur fond marine en attendant.
        val resources = LocalResources.current
        val iceberg by produceState<ImageBitmap?>(null, resources) {
            value = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(resources, R.drawable.iceberg)?.asImageBitmap()
            }
        }
        iceberg?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        // Centré quand tout tient, défilant sinon (petit écran, grande police).
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.difficulty_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    // Même fond que les cartes : le titre tombe souvent sur la glace blanche de l'iceberg.
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(CardScrim)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
                LengthChoice(viewModel.gameLength, viewModel::chooseLength)
                levels.forEach { level -> LevelCard(level) { viewModel.startGame(level.difficulty) } }
            }
        }
    }
}

/** Courte, normale ou sans fin, choisie avant la difficulté (le tap sur une difficulté lance la partie). */
@Composable
private fun LengthChoice(selected: GameLength, onSelect: (GameLength) -> Unit) {
    val options = listOf(
        GameLength.SHORT to stringResource(R.string.length_short),
        GameLength.NORMAL to stringResource(R.string.length_normal),
        GameLength.ENDLESS to stringResource(R.string.length_endless),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(CardScrim)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.length_title),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (length, label) ->
                SegmentedButton(
                    selected = length == selected,
                    onClick = { onSelect(length) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Color.White,
                        activeContentColor = AbwarColors.GreenDeep,
                        inactiveContainerColor = Color.Transparent,
                        inactiveContentColor = Color.White,
                        activeBorderColor = Color.White,
                        inactiveBorderColor = Color.White.copy(alpha = 0.7f),
                    ),
                    label = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                length.cards?.let { stringResource(R.string.length_cards, it) } ?: stringResource(R.string.length_endless_hint),
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LevelCard(level: Level, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = CardScrim),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(level.image),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(88.dp).clip(MaterialTheme.shapes.small),
            )
            Spacer(Modifier.width(16.dp))
            // La fourchette de gorgées est l'information qui décide ; la description vient en second.
            Column {
                Text(
                    stringResource(R.string.sips_range, level.difficulty.sips.first, level.difficulty.sips.last),
                    color = level.tint,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(level.text), color = Color.White, fontSize = 15.sp, lineHeight = 20.sp)
            }
        }
    }
}
