package br.vendas.app.ui.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme

/**
 * A text field with its label above it ("Nome", "Preço"), the forms' look since the 2026-12 design.
 * [optionalNote] ("(opcional)") follows the label in grey; [hint] is a grey line under the field,
 * replaced by [error] in red. TalkBack and the UI tests find the field by its label (see
 * [labelledField]), as with Material's floating label.
 */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    optionalNote: String? = null,
    placeholder: String? = null,
    prefix: String? = null,
    suffix: String? = null,
    /** A grey line under the field ("Sai no comprovante…"). */
    hint: String? = null,
    /** Shown under the field in red, and the border turns red. */
    error: String? = null,
    /** More than 1 makes a multi-line field (notes). */
    minLines: Int = 1,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    fieldModifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Column(modifier.fillMaxWidth()) {
        FieldLabel(label, optionalNote = optionalNote)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            shape = FieldShape,
            colors = fieldColors(),
            placeholder = placeholder?.let { { Text(it) } },
            prefix = prefix?.let { { Text("$it ", color = colors.muted, fontWeight = FontWeight.SemiBold) } },
            suffix = suffix?.let { { Text(it, color = colors.muted) } },
            trailingIcon = trailingIcon,
            isError = error != null,
            supportingText = (error ?: hint)?.let { { Text(it) } },
            singleLine = minLines == 1,
            minLines = minLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
            modifier = fieldModifier.fillMaxWidth().labelledField(listOfNotNull(label, optionalNote).joinToString(" ")),
        )
    }
}

/**
 * The dark label drawn above a field, with an optional grey note after it. Hidden from TalkBack
 * and the UI tests: the field itself carries the name ([labelledField]).
 */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, optionalNote: String? = null) {
    val colors = AppTheme.colors
    Text(
        buildAnnotatedString {
            append(text)
            if (optionalNote != null) {
                withStyle(SpanStyle(color = colors.muted, fontWeight = FontWeight.Normal)) { append(" $optionalNote") }
            }
        },
        style = MaterialTheme.typography.labelLarge,
        color = colors.ink,
        modifier = modifier.padding(start = 2.dp, bottom = 6.dp).clearAndSetSemantics {},
    )
}

/**
 * Names a text field whose label is drawn above it ([FieldLabel]): the text lets UI tests find the
 * field by its label, and the description is what screen readers say for an empty field.
 */
fun Modifier.labelledField(name: String): Modifier = semantics {
    text = AnnotatedString(name)
    contentDescription = name
}
