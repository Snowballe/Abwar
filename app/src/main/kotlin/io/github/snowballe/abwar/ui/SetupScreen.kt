package io.github.snowballe.abwar.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.snowballe.abwar.AbwarViewModel
import io.github.snowballe.abwar.R
import io.github.snowballe.abwar.engine.PlayersError

@Composable
fun SetupScreen(viewModel: AbwarViewModel) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val newFieldFocus = remember { FocusRequester() }
    var focusLast by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbwarColors.GreenDark, AbwarColors.GreenDeep)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Logo et titre dans la liste : ils défilent quand le clavier réduit la place.
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                // Logo détouré : pas de clip, sinon les pointes de l'explosion sont coupées.
                Image(
                    painterResource(R.drawable.logo),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp).size(160.dp),
                )
            }
            item {
                Text(
                    stringResource(R.string.players_title, viewModel.playerNames.count { it.isNotBlank() }),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            itemsIndexed(viewModel.playerNames) { index, name ->
                val isLast = index == viewModel.playerNames.lastIndex
                PlayerField(
                    index = index,
                    name = name,
                    onNameChange = { viewModel.renamePlayer(index, it) },
                    onRemove = { viewModel.removePlayer(index) }.takeIf { viewModel.playerNames.size > 1 },
                    modifier = if (isLast) Modifier.focusRequester(newFieldFocus) else Modifier,
                )
            }
            item {
                TextButton(
                    onClick = {
                        viewModel.addPlayer()
                        focusLast = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                    Text(stringResource(R.string.add_player), color = Color.White)
                }
            }
        }
        viewModel.playersError?.let { error ->
            Text(
                errorText(error),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(AbwarColors.Red)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { if (viewModel.confirmPlayers()) focusManager.clearFocus() },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AbwarColors.GreenDeep),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(stringResource(R.string.play), fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        TextButton(onClick = viewModel::openCards, modifier = Modifier.padding(vertical = 4.dp)) {
            Text(stringResource(R.string.my_cards_button, viewModel.customCards.size), color = Color.White)
        }
    }

    // Un joueur ajouté prend le focus : on peut taper son nom tout de suite.
    LaunchedEffect(focusLast, viewModel.playerNames.size) {
        if (focusLast) {
            listState.animateScrollToItem(viewModel.playerNames.size + 1)
            // Le champ peut ne pas être encore attaché si la liste n'a pas fini de défiler.
            runCatching { newFieldFocus.requestFocus() }
            focusLast = false
        }
    }
}

@Composable
private fun PlayerField(
    index: Int,
    name: String,
    onNameChange: (String) -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color.White,
        unfocusedBorderColor = Color.White.copy(alpha = 0.7f),
        focusedPlaceholderColor = Color.White.copy(alpha = 0.9f),
        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.9f),
        cursorColor = Color.White,
    )
    val label = name.ifBlank { stringResource(R.string.player_hint, index + 1) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = { Text(stringResource(R.string.player_hint, index + 1)) },
            singleLine = true,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = modifier.weight(1f),
        )
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.remove_player, label), tint = Color.White)
            }
        }
    }
}

@Composable
private fun errorText(error: PlayersError): String = when (error) {
    PlayersError.EmptyName -> stringResource(R.string.error_empty_name)
    is PlayersError.Duplicate -> stringResource(R.string.error_duplicate_name, error.name)
    is PlayersError.TooFew -> pluralStringResource(R.plurals.error_min_players, error.min, error.min)
}
