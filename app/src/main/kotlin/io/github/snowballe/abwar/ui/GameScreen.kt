package io.github.snowballe.abwar.ui

import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.ActiveRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GameScreen(viewModel: AbwarViewModel) {
    LandscapeAndAwake()
    var confirmQuit by rememberSaveable { mutableStateOf(false) }
    BackHandler { confirmQuit = true }

    val drawn = viewModel.card ?: return
    val background = animateColorAsState(
        drawn.card.backgroundColor?.let { runCatching { Color(it.toColorInt()) }.getOrNull() }
            ?: AbwarColors.cardBackgrounds[viewModel.cardNumber % AbwarColors.cardBackgrounds.size],
        label = "fond",
    )

    // Couleur lue au dessin : le fondu ne recompose pas l'écran à chaque image.
    Row(Modifier.fillMaxSize().drawBehind { drawRect(background.value) }) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            drawn.card.backgroundAsset?.let { path -> AssetBackground(path) }
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { confirmQuit = true }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.quit), tint = Color.White)
                    }
                    Image(painterResource(R.drawable.title), contentDescription = null, modifier = Modifier.height(32.dp))
                    Box(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.card_counter, viewModel.cardNumber, viewModel.deckSize),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (drawn.expiredRules.isNotEmpty()) {
                    Text(
                        stringResource(R.string.rule_ended, drawn.expiredRules.joinToString(" · ") { it.text.replace("**", "") }),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(AbwarColors.Scrim)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                AnimatedContent(
                    targetState = drawn,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "carte",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { current ->
                    Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            cardText(current.text),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = LocalTextStyle.current.copy(lineHeight = 1.25.em),
                            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 34.sp, stepSize = 1.sp),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                Button(
                    onClick = { viewModel.nextCard() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AbwarColors.GreenDeep),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    modifier = Modifier.align(Alignment.End).height(56.dp),
                ) {
                    Text(stringResource(R.string.next), fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        Sidebar(viewModel, Modifier.fillMaxHeight().fillMaxWidth(0.32f))
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = { Text(stringResource(R.string.quit_title)) },
            text = { Text(stringResource(R.string.quit_message)) },
            confirmButton = {
                TextButton(onClick = { confirmQuit = false; viewModel.quitGame() }) {
                    Text(stringResource(R.string.quit), color = AbwarColors.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmQuit = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Scores (dans l'ordre de saisie) puis règles en cours. */
@Composable
private fun Sidebar(viewModel: AbwarViewModel, modifier: Modifier) {
    LazyColumn(
        modifier.background(AbwarColors.Scrim).safeDrawingPadding().padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { SidebarTitle(stringResource(R.string.scores)) }
        items(viewModel.playerOrder, key = { "joueur:$it" }) { player ->
            ScoreRow(player, viewModel.scores[player] ?: 0, onChange = { viewModel.addSips(player, it) })
        }
        if (viewModel.activeRules.isNotEmpty()) {
            item { SidebarTitle(stringResource(R.string.rules_title), Modifier.padding(top = 16.dp)) }
            items(viewModel.activeRules, key = { "regle:${it.rule.postedAt}" }) { RuleRow(it) }
        }
    }
}

@Composable
private fun SidebarTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.5.sp,
        modifier = modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun ScoreRow(player: String, score: Int, onChange: (Int) -> Unit) {
    val addLabel = stringResource(R.string.add_sip, player)
    val removeLabel = stringResource(R.string.remove_sip, player)
    // Boutons dans les couleurs de l'appli, pas le violet par défaut de Material.
    val buttonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = Color.White.copy(alpha = 0.2f),
        contentColor = Color.White,
    )
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        FilledTonalIconButton(
            onClick = { onChange(-1) },
            colors = buttonColors,
            modifier = Modifier.semantics { contentDescription = removeLabel },
        ) {
            Text("−", fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        Text(
            player,
            color = Color.White,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Text(
            "$score",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 24.dp).padding(end = 4.dp),
        )
        FilledTonalIconButton(
            onClick = { onChange(1) },
            colors = buttonColors,
            modifier = Modifier.semantics { contentDescription = addLabel },
        ) {
            Text("+", fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun RuleRow(active: ActiveRule) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(cardText(active.rule.text), color = Color.White, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(
            if (active.remainingCards == 0) {
                stringResource(R.string.rule_last)
            } else {
                pluralStringResource(R.plurals.rule_remaining, active.remainingCards, active.remainingCards)
            },
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

/** Image de fond d'une carte, décodée hors du thread UI, sous le texte et assombrie. */
@Composable
private fun AssetBackground(path: String) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()
        }
    }
    bitmap?.let {
        Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
    }
}

/** Paysage et écran allumé le temps de la partie, rétablis en quittant l'écran. */
@Composable
private fun LandscapeAndAwake() {
    val activity = LocalActivity.current
    val view = LocalView.current
    DisposableEffect(activity, view) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        view.keepScreenOn = true
        onDispose {
            // Pendant la recréation due à la rotation, l'activité suivante reprend l'écran de jeu.
            if (activity?.isChangingConfigurations == false) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            view.keepScreenOn = false
        }
    }
}
