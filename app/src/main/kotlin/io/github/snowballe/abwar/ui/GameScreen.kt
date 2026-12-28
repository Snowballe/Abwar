package io.github.snowballe.abwar.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.ActiveRule
import io.github.snowballe.abwar.engine.PlayersError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Écran de jeu. Paysage : la carte à gauche, scores et règles à droite. Portrait : la carte prend
 * tout l'écran, scores et règles s'ouvrent dans un panneau. La bande du bas est le bouton SUIVANT.
 */
@Composable
fun GameScreen(viewModel: AbwarViewModel) {
    KeepScreenOn()
    var confirmQuit by rememberSaveable { mutableStateOf(false) }
    var panelOpen by rememberSaveable { mutableStateOf(false) }
    var joining by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf<String?>(null) }
    // Joueurs dont les gorgées de la carte ont été comptées d'un tap : remis à zéro à chaque carte.
    var counted by rememberSaveable(viewModel.cardNumber) { mutableStateOf(emptyList<String>()) }
    BackHandler { confirmQuit = true }

    val drawn = viewModel.card
    val background = animateColorAsState(
        drawn?.card?.backgroundColor?.let { runCatching { Color(it.toColorInt()) }.getOrNull() }
            ?: AbwarColors.cardBackgrounds[viewModel.cardNumber % AbwarColors.cardBackgrounds.size],
        label = "fond",
    )
    val panel: @Composable (wide: Boolean) -> Unit = { wide ->
        PanelContent(
            viewModel,
            wide,
            cardSips = viewModel.card?.countedSips,
            counted = counted,
            onCount = { player, sips ->
                val done = player in counted
                viewModel.addSips(player, if (done) -sips else sips)
                counted = if (done) counted - player else counted + player
            },
            onJoin = { joining = true },
            onLeave = { leaving = it },
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            // Couleur lue au dessin : le fondu ne recompose pas l'écran à chaque image.
            Row(Modifier.fillMaxSize().drawBehind { drawRect(background.value) }) {
                CardArea(viewModel, onQuit = { confirmQuit = true }, onPanel = null, landscape = true, modifier = Modifier.weight(1f).fillMaxHeight())
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.32f)
                        .background(AbwarColors.Scrim)
                        .safePadding(WindowInsetsSides.End + WindowInsetsSides.Vertical),
                ) { panel(false) }
            }
        } else {
            CardArea(
                viewModel,
                onQuit = { confirmQuit = true },
                onPanel = { panelOpen = true },
                landscape = false,
                modifier = Modifier.fillMaxSize().drawBehind { drawRect(background.value) },
            )
        }
    }

    if (panelOpen) {
        PanelSheet(onDismiss = { panelOpen = false }) { panel(true) }
    }
    if (joining) {
        JoinDialog(onJoin = viewModel::joinGame, onDismiss = { joining = false })
    }
    leaving?.let { name ->
        LeaveDialog(name, onLeave = { viewModel.leaveGame(name) }, onDismiss = { leaving = null })
    }
    if (confirmQuit) {
        QuitDialog(
            endless = viewModel.isEndless,
            onConfirm = {
                confirmQuit = false
                if (viewModel.isEndless) viewModel.endGame() else viewModel.quitGame()
            },
            onDismiss = { confirmQuit = false },
        )
    }
}

/**
 * Carte : barre du haut, texte, règles terminées, et SUIVANT. Sans carte tirée, la question
 * « Tout le monde est prêt ? » attend que la table soit prête.
 */
@Composable
private fun CardArea(viewModel: AbwarViewModel, onQuit: () -> Unit, onPanel: (() -> Unit)?, landscape: Boolean, modifier: Modifier) {
    val drawn = viewModel.card
    Box(modifier) {
        drawn?.card?.backgroundAsset?.let { path -> AssetBackground(path) }
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .safePadding(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                TopBar(viewModel, onQuit, onPanel)
                if (drawn != null && drawn.expiredRules.isNotEmpty()) {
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
                    Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            current?.let { cardText(it.text) } ?: AnnotatedString(stringResource(R.string.everyone_ready)),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = LocalTextStyle.current.copy(lineHeight = 1.25.em),
                            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 34.sp, stepSize = 1.sp),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            NextBand(landscape, onClick = { viewModel.nextCard() })
        }
    }
}

@Composable
private fun TopBar(viewModel: AbwarViewModel, onQuit: () -> Unit, onPanel: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onQuit) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(if (viewModel.isEndless) R.string.end_game else R.string.quit),
                tint = Color.White,
            )
        }
        Image(painterResource(R.drawable.title), contentDescription = null, modifier = Modifier.height(28.dp))
        Spacer(Modifier.weight(1f))
        if (onPanel != null) {
            PanelButton(viewModel.activeRules.size, onPanel)
            Spacer(Modifier.width(8.dp))
        }
        if (viewModel.card != null) Text(
            viewModel.totalCards?.let { stringResource(R.string.card_counter, viewModel.cardNumber, it) }
                ?: stringResource(R.string.card_counter_endless, viewModel.cardNumber),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 4.dp),
        )
    }
}

/** Ouvre le panneau des scores en portrait ; le badge compte les règles en cours. */
@Composable
private fun PanelButton(rules: Int, onClick: () -> Unit) {
    val badgeLabel = pluralStringResource(R.plurals.panel_rules_badge, rules, rules)
    BadgedBox(
        badge = {
            if (rules > 0) Badge(containerColor = AbwarColors.Red, contentColor = Color.White) { Text("$rules") }
        },
        modifier = Modifier.semantics(mergeDescendants = true) { if (rules > 0) contentDescription = badgeLabel },
    ) {
        FilledTonalButton(
            onClick = onClick,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White.copy(alpha = 0.2f), contentColor = Color.White),
        ) {
            Text(stringResource(R.string.panel_button), fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Toute la bande du bas est le bouton : on peut la toucher sans viser. */
/**
 * SUIVANT. En portrait, la bande du bas sur toute la largeur. En paysage, un bouton arrondi décollé
 * des bords : tenu à deux mains, un pouce sur le bord ne doit pas faire passer une carte.
 */
@Composable
private fun NextBand(landscape: Boolean, onClick: () -> Unit) {
    val shape = if (landscape) RoundedCornerShape(percent = 50) else RectangleShape
    Box(
        Modifier
            .then(if (landscape) Modifier.safePadding(WindowInsetsSides.Bottom).padding(start = 32.dp, end = 24.dp, bottom = 12.dp) else Modifier)
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (landscape) Modifier else Modifier.safePadding(WindowInsetsSides.Bottom))
            .safePadding(WindowInsetsSides.Horizontal)
            .heightIn(min = if (landscape) 60.dp else 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.next),
            color = AbwarColors.GreenDeep,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AbwarColors.Navy,
        contentColor = Color.White,
    ) {
        Box(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(bottom = 16.dp)) { content() }
    }
}

/** Scores des joueurs présents, « + joueur », puis règles en cours. */
@Composable
private fun PanelContent(
    viewModel: AbwarViewModel,
    wide: Boolean,
    cardSips: Int?,
    counted: List<String>,
    onCount: (player: String, sips: Int) -> Unit,
    onJoin: () -> Unit,
    onLeave: (String) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = if (wide) 0.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { SidebarTitle(stringResource(R.string.scores)) }
        items(viewModel.playerOrder, key = { "joueur:$it" }) { player ->
            ScoreRow(
                player,
                viewModel.scores[player] ?: 0,
                showLeave = wide,
                stacked = !wide,
                cardSips = cardSips,
                counted = player in counted,
                onCount = { cardSips?.let { onCount(player, it) } },
                onChange = { viewModel.addSips(player, it) },
                onLeave = { onLeave(player) },
            )
        }
        item {
            TextButton(onClick = onJoin) {
                Text(stringResource(R.string.join_player), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        if (viewModel.activeRules.isNotEmpty()) {
            item { SidebarTitle(stringResource(R.string.rules_title), Modifier.padding(top = 8.dp)) }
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

/**
 * Un appui long sur le nom fait partir le joueur ; en portrait, une croix le propose aussi. Quand la
 * carte donne des gorgées, « +N » les compte d'un tap, et un second tap annule. [stacked] met le nom
 * sur sa propre ligne, au-dessus des boutons.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScoreRow(
    player: String,
    score: Int,
    showLeave: Boolean,
    stacked: Boolean,
    cardSips: Int?,
    counted: Boolean,
    onCount: () -> Unit,
    onChange: (Int) -> Unit,
    onLeave: () -> Unit,
) {
    val addLabel = stringResource(R.string.add_sip, player)
    val removeLabel = stringResource(R.string.remove_sip, player)
    val leaveLabel = stringResource(R.string.leave_player, player)
    // Boutons dans les couleurs de l'appli, pas le violet par défaut de Material.
    val buttonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = Color.White.copy(alpha = 0.2f),
        contentColor = Color.White,
    )
    val name: @Composable (Modifier) -> Unit = { modifier ->
        Text(
            player,
            color = Color.White,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
                .combinedClickable(onClick = {}, onLongClick = onLeave, onLongClickLabel = leaveLabel)
                .semantics { customActions = listOf(CustomAccessibilityAction(leaveLabel) { onLeave(); true }) },
        )
    }
    val minus: @Composable () -> Unit = {
        FilledTonalIconButton(
            onClick = { onChange(-1) },
            colors = buttonColors,
            modifier = Modifier.semantics { contentDescription = removeLabel },
        ) {
            Text("−", fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
    }
    val scoreAndPlus: @Composable () -> Unit = {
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
    if (stacked) {
        // Panneau étroit du paysage : le nom a toute la largeur, les boutons passent dessous.
        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            name(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                minus()
                Spacer(Modifier.width(4.dp))
                scoreAndPlus()
                Spacer(Modifier.weight(1f))
                if (cardSips != null) CardSipsButton(player, cardSips, counted, onCount)
            }
        }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        minus()
        name(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 12.dp))
        scoreAndPlus()
        if (cardSips != null) {
            Spacer(Modifier.width(4.dp))
            CardSipsButton(player, cardSips, counted, onCount)
        }
        if (showLeave) {
            IconButton(onClick = onLeave) {
                Icon(Icons.Default.Close, contentDescription = leaveLabel, tint = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

/** « +N » : ajoute les gorgées de la carte ; une fois compté, « ✓ » atténué, et un tap annule. */
@Composable
private fun CardSipsButton(player: String, sips: Int, counted: Boolean, onClick: () -> Unit) {
    val label = if (counted) {
        pluralStringResource(R.plurals.undo_card_sips, sips, sips, player)
    } else {
        pluralStringResource(R.plurals.add_card_sips, sips, sips, player)
    }
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (counted) Color.White.copy(alpha = 0.12f) else Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (counted) "✓" else "+$sips",
            color = if (counted) Color.White.copy(alpha = 0.6f) else AbwarColors.GreenDeep,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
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
        Text(active.rule.text, color = Color.White, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun JoinDialog(onJoin: (String) -> PlayersError?, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val texts = playersErrorTexts()
    fun submit() {
        val failure = onJoin(name)
        if (failure == null) onDismiss() else error = texts(failure)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.join_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; error = null },
                placeholder = { Text(stringResource(R.string.join_hint)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = name.isNotBlank()) { Text(stringResource(R.string.join_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun LeaveDialog(name: String, onLeave: () -> PlayersError?, onDismiss: () -> Unit) {
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val texts = playersErrorTexts()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.leave_title, name)) },
        text = {
            Column {
                Text(stringResource(R.string.leave_message))
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = AbwarColors.Red, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onLeave()?.let { error = texts(it) } ?: onDismiss() }, enabled = error == null) {
                Text(stringResource(R.string.leave_confirm), color = AbwarColors.Red)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun QuitDialog(endless: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (endless) R.string.end_game_title else R.string.quit_title)) },
        text = { Text(stringResource(if (endless) R.string.end_game_message else R.string.quit_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(if (endless) R.string.end_game else R.string.quit), color = AbwarColors.Red)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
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

/** Écran allumé le temps de la partie. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
