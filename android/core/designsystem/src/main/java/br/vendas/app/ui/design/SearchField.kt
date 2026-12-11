package br.vendas.app.ui.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/** The pill-shaped search box at the top of a list, with an X to clear it once something is typed. */
@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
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
        shape = FieldShape,
        colors = fieldColors().copy(unfocusedIndicatorColor = AppTheme.colors.card),
        modifier = modifier.fillMaxWidth(),
    )
}
