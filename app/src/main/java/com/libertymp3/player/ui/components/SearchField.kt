package com.libertymp3.player.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.libertymp3.player.R
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle

/**
 * Shared search input for every search panel.
 *
 * The editable [TextFieldValue] (text + caret + IME composition) lives locally and is changed
 * synchronously by the input method. The parent [query] is only adopted when it really differs
 * (clear button, suggestion tap, switching source), so async search refreshes, debounced
 * loading and StateFlow recompositions never move the caret, restart word composition or
 * swallow trailing spaces while the user is typing a multi-word query.
 */
@Composable
fun HarmoniaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val focusManager = LocalFocusManager.current
    var value by remember {
        mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
    }

    LaunchedEffect(query) {
        if (query != value.text) {
            value = TextFieldValue(text = query, selection = TextRange(query.length))
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = { updated ->
            value = updated
            if (updated.text != query) onQueryChange(updated.text)
        },
        modifier = modifier,
        placeholder = { Text(placeholder) },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null)
        },
        trailingIcon = {
            if (value.text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        value = TextFieldValue(text = "", selection = TextRange(0))
                        onQueryChange("")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.clear_search),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSearch?.invoke()
            }
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainer.copy(alpha = style.cardAlpha),
            unfocusedContainerColor = colors.surfaceContainer.copy(alpha = style.cardAlpha),
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = style.cardBorder ?: colors.outlineVariant,
        ),
    )
}
