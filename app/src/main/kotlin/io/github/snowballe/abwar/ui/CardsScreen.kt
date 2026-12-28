package io.github.snowballe.abwar.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.ImportResult
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.CardDraft
import io.github.snowballe.abwar.engine.CardRules
import io.github.snowballe.abwar.engine.DraftError
import io.github.snowballe.abwar.engine.PLAYER_TAG
import io.github.snowballe.abwar.engine.SIPS_TAG
import kotlinx.coroutines.launch

private const val NOT_EDITING = -1
private const val NEW_CARD = -2
private const val DEFAULT_DURATION = 5
private const val PREVIEW_SIPS = 3

/** « Mes cartes » : liste des cartes perso, édition, partage et import. */
@Composable
fun CardsScreen(viewModel: AbwarViewModel) {
    var editing by rememberSaveable { mutableIntStateOf(NOT_EDITING) }
    val labels = rememberTagLabels()

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbwarColors.GreenDark, AbwarColors.GreenDeep))),
    ) {
        if (editing == NOT_EDITING) {
            CardList(viewModel, labels, onEdit = { editing = it })
        } else {
            val original = if (editing == NEW_CARD) null else viewModel.customCards.getOrNull(editing)
            CardEditor(
                original = original,
                previewNames = previewNames(viewModel.playerNames),
                labels = labels,
                onSave = { draft -> if (viewModel.saveCard(original?.let { editing }, draft)) editing = NOT_EDITING },
                onClose = { editing = NOT_EDITING },
            )
        }
    }
}

@Composable
private fun CardList(viewModel: AbwarViewModel, labels: TagLabels, onEdit: (Int) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var importing by rememberSaveable { mutableStateOf(false) }
    var helping by rememberSaveable { mutableStateOf(false) }
    // Texte reçu par le menu Partager : la confirmation d'import s'ouvre d'elle-même.
    LaunchedEffect(viewModel.pendingImport) { if (viewModel.pendingImport != null) importing = true }

    val deletedMessage = stringResource(R.string.cards_deleted)
    val undoLabel = stringResource(R.string.cards_undo)
    val shareIntro = stringResource(R.string.cards_share_intro)
    val shareTitle = stringResource(R.string.cards_share)

    fun announce(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
        Header(
            stringResource(R.string.cards_title, viewModel.customCards.size),
            onBack = viewModel::back,
            onHelp = { helping = true }.takeIf { viewModel.customCards.isNotEmpty() },
        )
        if (viewModel.customCardsLost) {
            Notice(stringResource(R.string.cards_file_lost), Modifier.padding(bottom = 8.dp))
        }
        if (viewModel.customCards.isEmpty()) {
            EmptyState(Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(viewModel.customCards) { index, draft ->
                    CardItem(
                        draft = draft,
                        labels = labels,
                        onEdit = { onEdit(index) },
                        onDelete = {
                            val removed = viewModel.deleteCard(index)
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val result = snackbar.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Long)
                                if (result == SnackbarResult.ActionPerformed) viewModel.restoreCard(index, removed)
                            }
                        },
                    )
                }
            }
        }
        Button(
            onClick = { onEdit(NEW_CARD) },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AbwarColors.GreenDeep),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.cards_new), fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (viewModel.customCards.isNotEmpty()) TextButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, viewModel.shareText(shareIntro))
                    context.startActivity(Intent.createChooser(send, shareTitle))
                },
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(shareTitle, color = Color.White)
            }
            TextButton(onClick = { importing = true }) {
                Text(stringResource(R.string.cards_import), color = Color.White)
            }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 120.dp)) {
        Snackbar(it, actionColor = AbwarColors.Green)
    }
    }

    if (helping) {
        AlertDialog(
            onDismissRequest = { helping = false },
            title = { Text(stringResource(R.string.cards_help_title)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { HelpPoints(Color.Unspecified) } },
            confirmButton = { TextButton(onClick = { helping = false }) { Text(stringResource(R.string.cards_help_ok)) } },
        )
    }

    if (importing) {
        val summary = importSummary()
        ImportDialog(
            initial = viewModel.pendingImport,
            onImport = { text ->
                viewModel.importCards(text)?.also { importing = false; viewModel.clearPendingImport(); announce(summary(it)) } != null
            },
            onDismiss = { importing = false; viewModel.clearPendingImport() },
        )
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit, onHelp: (() -> Unit)? = null) {
    val helpLabel = stringResource(R.string.cards_help)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
        }
        Text(
            title,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onHelp != null) {
            IconButton(onClick = onHelp) {
                Text(
                    "?",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.semantics { contentDescription = helpLabel },
                )
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Contour de carte sobre, dans le blanc de l'écran.
        Box(
            Modifier
                .size(width = 64.dp, height = 88.dp)
                .border(2.dp, Color.White, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.cards_empty_title),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.cards_empty_text), color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(AbwarColors.Scrim).padding(14.dp),
        ) {
            Text(
                stringResource(R.string.cards_help_title),
                color = Color.White,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
            )
            HelpPoints(Color.White)
        }
    }
}

/** Notice de « Mes cartes », dans le dialogue « ? » ou en ligne quand la liste est vide. */
@Composable
private fun HelpPoints(color: Color) {
    stringArrayResource(R.array.cards_help_points).forEach { point ->
        Row(Modifier.padding(vertical = 3.dp)) {
            Text("•", color = color, fontWeight = FontWeight.Black, modifier = Modifier.width(16.dp))
            Text(point, color = color, fontSize = 15.sp)
        }
    }
}

@Composable
private fun CardItem(draft: CardDraft, labels: TagLabels, onEdit: () -> Unit, onDelete: () -> Unit) {
    val error = CardRules.validate(draft)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(AbwarColors.Scrim)
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(labels.render(draft.text), color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis)
            draft.durationCards?.let { n ->
                Text(
                    pluralStringResource(R.plurals.cards_rule_badge, n, n),
                    color = AbwarColors.Green,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (error != null) {
                Notice(stringResource(R.string.cards_not_played, draftErrorText(error)), Modifier.padding(top = 6.dp))
            }
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.cards_edit), tint = Color.White)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.cards_delete), tint = Color.White)
        }
    }
}

/** Message d'alerte blanc sur rouge (contraste ≥ 4,5:1). */
@Composable
private fun Notice(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(AbwarColors.Red)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ImportDialog(initial: String?, onImport: (String) -> Boolean, onDismiss: () -> Unit) {
    var text by rememberSaveable(initial) { mutableStateOf(initial.orEmpty()) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cards_import_title)) },
        text = {
            Column {
                Text(stringResource(R.string.cards_import_text))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; failed = false },
                    placeholder = { Text(stringResource(R.string.cards_import_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    isError = failed,
                    supportingText = if (failed) {
                        { Text(stringResource(R.string.cards_import_failed)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = {
                    scope.launch {
                        clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.let {
                            text = it.toString()
                            failed = false
                        }
                    }
                }) { Text(stringResource(R.string.cards_paste)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { failed = !onImport(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.cards_import))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun importSummary(): (ImportResult) -> String {
    val res = LocalResources.current
    return { r ->
        if (r.added == 0) {
            res.getString(R.string.cards_import_nothing_new)
        } else {
            buildList {
                add(res.getQuantityString(R.plurals.cards_imported, r.added, r.added))
                if (r.invalid > 0) add(res.getQuantityString(R.plurals.cards_imported_invalid, r.invalid, r.invalid))
                if (r.duplicates > 0) add(res.getQuantityString(R.plurals.cards_imported_duplicates, r.duplicates, r.duplicates))
            }.joinToString(", ")
        }
    }
}

@Composable
private fun CardEditor(
    original: CardDraft?,
    previewNames: List<String>,
    labels: TagLabels,
    onSave: (CardDraft) -> Unit,
    onClose: () -> Unit,
) {
    val start = original ?: CardDraft("")
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(start.text, TextRange(start.text.length)))
    }
    var lasting by rememberSaveable { mutableStateOf(start.durationCards != null) }
    var duration by rememberSaveable { mutableIntStateOf(start.durationCards ?: DEFAULT_DURATION) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    val draft = CardDraft(value.text, duration.takeIf { lasting })
    val error = CardRules.validate(draft)
    val changed = draft.copy(text = draft.text.trim()) != start.copy(text = start.text.trim())
    val close = { if (changed) confirmDiscard = true else onClose() }
    BackHandler(onBack = close)

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            // Tout défile d'un bloc : en paysage, le clavier ne laisse presque rien à un bouton fixé en bas.
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Header(stringResource(if (original == null) R.string.cards_new_title else R.string.cards_edit_title), onBack = close)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = value,
                onValueChange = { value = keepTagsWhole(value, it) },
                placeholder = { Text(stringResource(R.string.cards_text_hint)) },
                visualTransformation = remember(labels) { TagTransformation(labels) },
                minLines = 4,
                colors = whiteFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                supportingText = {
                    Text(
                        stringResource(R.string.cards_length, value.text.trim().length, CardRules.MAX_LENGTH),
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TagChip(
                    stringResource(R.string.cards_add_player),
                    enabled = findTags(value.text).count { value.text.substring(it) == PLAYER_TAG } < CardRules.MAX_PLAYERS,
                ) { value = insertTag(value, PLAYER_TAG) }
                TagChip(stringResource(R.string.cards_add_sips), enabled = true) { value = insertTag(value, SIPS_TAG) }
            }
            Text(stringResource(R.string.cards_tags_help), color = Color.White, fontSize = 13.sp)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.toggleable(value = lasting, role = Role.Switch, onValueChange = { lasting = it }),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.cards_lasting), color = Color.White, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.cards_lasting_help), color = Color.White, fontSize = 13.sp)
                }
                Switch(
                    checked = lasting,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AbwarColors.GreenDeep,
                        checkedTrackColor = Color.White,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = AbwarColors.GreenDeep,
                        uncheckedBorderColor = Color.White,
                    ),
                )
            }
            if (lasting) DurationPicker(duration, onChange = { duration = it })

            when (error) {
                null -> Preview(CardRules.preview(draft, previewNames, PREVIEW_SIPS), duration.takeIf { lasting })
                DraftError.Empty -> Text(stringResource(R.string.cards_empty_hint), color = Color.White)
                else -> Notice(draftErrorText(error))
            }
        }
        Button(
            onClick = { onSave(draft) },
            enabled = error == null,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = AbwarColors.GreenDeep,
                disabledContainerColor = Color.White.copy(alpha = 0.5f),
                disabledContentColor = AbwarColors.GreenDeep,
            ),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(56.dp),
        ) {
            Text(stringResource(R.string.cards_save), fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.cards_discard_title)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) {
                    Text(stringResource(R.string.cards_discard), color = AbwarColors.Red)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.cards_keep_editing)) } },
        )
    }
}

@Composable
private fun TagChip(label: String, enabled: Boolean, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, fontWeight = FontWeight.Bold) },
        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = AbwarColors.Navy,
            labelColor = Color.White,
            leadingIconContentColor = Color.White,
            disabledContainerColor = AbwarColors.Navy.copy(alpha = 0.5f),
            disabledLabelColor = Color.White.copy(alpha = 0.7f),
            disabledLeadingIconContentColor = Color.White.copy(alpha = 0.7f),
        ),
        border = null,
    )
}

@Composable
private fun DurationPicker(duration: Int, onChange: (Int) -> Unit) {
    val range = CardRules.DURATION_RANGE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(MaterialTheme.shapes.medium).background(AbwarColors.Scrim).padding(horizontal = 4.dp),
    ) {
        IconButton(onClick = { onChange(duration - 1) }, enabled = duration > range.first) {
            Text("−", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
        Text(
            pluralStringResource(R.plurals.cards_duration, duration, duration),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(150.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(onClick = { onChange(duration + 1) }, enabled = duration < range.last) {
            Text("+", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun Preview(text: String, duration: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.cards_preview), color = Color.White, fontWeight = FontWeight.Black)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .clip(MaterialTheme.shapes.large)
                .background(AbwarColors.Navy)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(cardText(text), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        duration?.let {
            Text(pluralStringResource(R.plurals.cards_rule_badge, it, it), color = Color.White, fontSize = 13.sp)
        }
    }
}

@Composable
private fun draftErrorText(error: DraftError): String = when (error) {
    DraftError.Empty -> stringResource(R.string.cards_error_empty)
    is DraftError.TooLong -> stringResource(R.string.cards_error_too_long, error.max)
    is DraftError.TooManyPlayers -> stringResource(R.string.cards_error_too_many_players, error.max)
    is DraftError.MalformedTag -> stringResource(R.string.cards_error_malformed, error.fragment)
    is DraftError.BadDuration -> stringResource(R.string.cards_error_duration, error.min, error.max)
}

@Composable
private fun rememberTagLabels(): TagLabels {
    val player = stringResource(R.string.cards_tag_player)
    val sips = stringResource(R.string.cards_tag_sips)
    return remember(player, sips) {
        TagLabels(player, sips, SpanStyle(color = Color.White, background = AbwarColors.Navy, fontWeight = FontWeight.Bold))
    }
}

/** Prénoms de l'accueil, complétés par des prénoms d'exemple pour remplir chaque `%plr%`. */
@Composable
private fun previewNames(entered: List<String>): List<String> {
    val examples = stringArrayResource(R.array.cards_preview_players)
    val names = entered.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    return (names + examples.filter { e -> names.none { it.equals(e, ignoreCase = true) } }).take(CardRules.MAX_PLAYERS)
}

@Composable
private fun whiteFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color.White,
    unfocusedBorderColor = Color.White.copy(alpha = 0.7f),
    focusedPlaceholderColor = Color.White.copy(alpha = 0.9f),
    unfocusedPlaceholderColor = Color.White.copy(alpha = 0.9f),
    cursorColor = Color.White,
)
