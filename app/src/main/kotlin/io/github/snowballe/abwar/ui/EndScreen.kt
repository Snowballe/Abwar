package io.github.snowballe.abwar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.PlayerResult

@Composable
fun EndScreen(viewModel: AbwarViewModel) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbwarColors.Navy, Color.Black)))
            .safeDrawingPadding()
            .padding(20.dp),
    ) {
        // En paysage (retour de la partie), le classement a sa colonne : sinon on n'en voit qu'une ligne.
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(0.4f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Header()
                    Spacer(Modifier.height(24.dp))
                    Actions(viewModel)
                }
                Spacer(Modifier.width(24.dp))
                Ranking(viewModel.results, Modifier.weight(0.6f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Header()
                Ranking(viewModel.results, Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp))
                Actions(viewModel)
            }
        }
    }
}

@Composable
private fun Header() {
    Text(stringResource(R.string.end_title), color = AbwarColors.Green, fontSize = 36.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.height(4.dp))
    Text(stringResource(R.string.end_ranking), color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
}

@Composable
private fun ColumnScope.Actions(viewModel: AbwarViewModel) {
    // Même bouton principal que JOUER : blanc et vert foncé (le vert de la marque sous du blanc est à 2:1).
    Button(
        onClick = viewModel::replay,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AbwarColors.GreenDeep),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Text(stringResource(R.string.replay), fontSize = 20.sp, fontWeight = FontWeight.Black)
    }
    Spacer(Modifier.height(4.dp))
    TextButton(onClick = viewModel::changePlayers, modifier = Modifier.align(Alignment.CenterHorizontally)) {
        Text(stringResource(R.string.new_players), color = Color.White)
    }
}

@Composable
private fun Ranking(results: List<PlayerResult>, modifier: Modifier) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        itemsIndexed(results) { rank, result ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.White.copy(alpha = if (rank == 0) 0.22f else 0.1f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${rank + 1}.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text(
                    result.name,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(pluralStringResource(R.plurals.end_sips, result.sipsDrunk, result.sipsDrunk), color = Color.White)
                    Text(
                        stringResource(R.string.end_distribute, result.toDistribute),
                        color = AbwarColors.Green,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
