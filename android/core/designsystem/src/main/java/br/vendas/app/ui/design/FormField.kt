package br.vendas.app.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme

/**
 * A text field with its label above it ("Nome", "Preço"), as in the sheets of the owner's
 * reference: [prefix] ("R$") in grey inside the field and [hint] in grey under it. TalkBack and
 * the UI tests find the field by its label (the field's text and description), as with Material's
 * floating label; the text drawn above it is hidden from them.
 *
 * [labelNote] is a grey word after the label ("Observações (opcional)"), [leading] a box drawn
 * left of the field (the "+55" of the WhatsApp number), and [minLines] above 1 makes it a
 * multi-line field (notes).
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
    labelNote: String? = null,
    minLines: Int = 1,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Column(modifier.fillMaxWidth()) {
        Text(
            buildAnnotatedString {
                append(label)
                if (labelNote != null) {
                    append(" ")
                    withStyle(SpanStyle(color = colors.muted, fontWeight = FontWeight.Normal)) { append(labelNote) }
                }
            },
            style = MaterialTheme.typography.labelLarge,
            color = colors.ink,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp).clearAndSetSemantics {},
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            leading?.invoke()
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                shape = FieldShape,
                colors = fieldColors(),
                placeholder = placeholder?.let { { Text(it) } },
                prefix = prefix?.let { { Text("$it ", color = colors.muted, fontWeight = FontWeight.SemiBold) } },
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                singleLine = minLines == 1,
                minLines = minLines,
                keyboardOptions = keyboardOptions,
                visualTransformation = visualTransformation,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        // Text lets UI tests find the field by its label; screen readers need the
                        // description, since an empty field without a placeholder has nothing else to say.
                        text = AnnotatedString(label)
                        contentDescription = label
                    },
            )
        }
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
