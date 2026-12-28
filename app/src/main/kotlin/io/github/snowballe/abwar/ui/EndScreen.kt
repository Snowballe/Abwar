package io.github.snowballe.abwar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R

@Composable
fun EndScreen(viewModel: AbwarViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbwarColors.Navy, Color.Black)))
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.end_title), color = AbwarColors.Green, fontSize = 36.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.end_ranking), color = Color.White, fontWeight = FontWeight.Bold)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(viewModel.results) { rank, result ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(Color.White.copy(alpha = if (rank == 0) 0.25f else 0.1f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${rank + 1}.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text(
                        result.name,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(pluralStringResource(R.plurals.end_sips, result.sipsDrunk, result.sipsDrunk), color = Color.White)
                        Text(stringResource(R.string.end_distribute, result.toDistribute), color = AbwarColors.Green)
                    }
                }
            }
        }
        Button(
            onClick = viewModel::replay,
            colors = ButtonDefaults.buttonColors(containerColor = AbwarColors.Green, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(stringResource(R.string.replay), fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        TextButton(onClick = viewModel::changePlayers) {
            Text(stringResource(R.string.new_players), color = Color.White)
        }
    }
}
