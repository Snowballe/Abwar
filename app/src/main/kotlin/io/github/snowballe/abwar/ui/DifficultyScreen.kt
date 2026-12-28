package io.github.snowballe.abwar.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.Difficulty

private data class Level(val difficulty: Difficulty, @StringRes val text: Int, @DrawableRes val image: Int, val tint: Color)

private val levels = listOf(
    Level(Difficulty.EASY, R.string.difficulty_easy, R.drawable.difficulty_easy, AbwarColors.difficultyTints[0]),
    Level(Difficulty.MEDIUM, R.string.difficulty_medium, R.drawable.difficulty_medium, AbwarColors.difficultyTints[1]),
    Level(Difficulty.HARD, R.string.difficulty_hard, R.drawable.difficulty_hard, AbwarColors.difficultyTints[2]),
)

@Composable
fun DifficultyScreen(viewModel: AbwarViewModel) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.iceberg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.difficulty_title),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
            )
            levels.forEach { level -> LevelCard(level) { viewModel.startGame(level.difficulty) } }
        }
    }
}

@Composable
private fun LevelCard(level: Level, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(level.image),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(96.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stringResource(level.text), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.sips_range, level.difficulty.sips.first, level.difficulty.sips.last),
                    color = level.tint,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}
