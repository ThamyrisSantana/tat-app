package br.vendas.app.ui.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/**
 * The search box at the top of a list, with an X to clear it once something is typed. White by
 * default; [filled] makes it light grey with no border, as in the pickers inside a sheet (owner's
 * design of 2026-12-15), where it sits on white. It still gets the navy border while focused.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    shape: Shape = PillShape,
) {
    val colors = AppTheme.colors
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(AppIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(AppIcons.Close, contentDescription = stringResource(R.string.action_clear_search), modifier = Modifier.size(18.dp))
                }
            }
        },
        singleLine = true,
        shape = shape,
        colors = if (filled) {
            fieldColors().copy(
                focusedContainerColor = colors.sunken,
                unfocusedContainerColor = colors.sunken,
                unfocusedIndicatorColor = Color.Transparent,
                focusedPlaceholderColor = colors.muted,
                unfocusedPlaceholderColor = colors.muted,
                focusedLeadingIconColor = colors.muted,
                unfocusedLeadingIconColor = colors.muted,
            )
        } else {
            fieldColors().copy(unfocusedIndicatorColor = colors.card)
        },
        modifier = modifier.fillMaxWidth(),
    )
}
