package br.vendas.app.ui.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme

/**
 * A text field with its label above it ("Nome", "Preço"), as in the sheets of the owner's
 * reference: [prefix] ("R$") in grey inside the field and [hint] in grey under it. TalkBack and
 * the UI tests find the field by its label (the field's text and description), as with Material's
 * floating label; the text drawn above it is hidden from them.
 */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    prefix: String? = null,
    /** A grey line under the field ("Mudar o preço não altera vendas já registradas."). */
    hint: String? = null,
    /** Shown under the field in red instead of [hint], and the border turns red. */
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = AppTheme.colors
    Column(modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.ink,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp).clearAndSetSemantics {},
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            shape = FieldShape,
            colors = fieldColors(),
            placeholder = placeholder?.let { { Text(it) } },
            prefix = prefix?.let { { Text("$it ", color = colors.muted, fontWeight = FontWeight.SemiBold) } },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    // Text lets UI tests find the field by its label; screen readers need the
                    // description, since an empty field without a placeholder has nothing else to say.
                    text = AnnotatedString(label)
                    contentDescription = label
                },
        )
        if (hint != null && error == null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp),
            )
        }
    }
}
