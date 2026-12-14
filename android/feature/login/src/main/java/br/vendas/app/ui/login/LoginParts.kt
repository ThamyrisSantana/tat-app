package br.vendas.app.ui.login

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import br.vendas.app.core.ui.R
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.BrandWatermark
import br.vendas.app.ui.design.FieldLabel
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.IconActionButton
import br.vendas.app.ui.design.TileShape
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.design.labelledField
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.core.designsystem.R as DesignR

/** Violet screen with the form on a white sheet at the bottom; scrolls above the keyboard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuthLayout(hero: @Composable ColumnScope.() -> Unit, form: @Composable ColumnScope.() -> Unit) {
    val colors = AppTheme.colors
    LightStatusBarIcons()
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.inverseCard).imePadding()) {
        val scroll = rememberScrollState()
        val keyboardOpen = WindowInsets.isImeVisible
        LaunchedEffect(keyboardOpen, scroll.maxValue) {
            if (keyboardOpen) scroll.animateScrollTo(scroll.maxValue)
        }
        BrandWatermark(Modifier.align(Alignment.TopEnd).offset(x = 150.dp, y = (-90).dp), size = 420.dp, alpha = 0.12f)
        Column(Modifier.fillMaxSize().verticalScroll(scroll).heightIn(min = maxHeight)) {
            Column(
                Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = hero,
            )
            Spacer(Modifier.weight(1f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(colors.card)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = form,
            )
        }
    }
}

@Composable
internal fun BrandHero() {
    val colors = AppTheme.colors
    Box(Modifier.size(48.dp).clip(TileShape).background(colors.card), contentAlignment = Alignment.Center) {
        BrandLogo(height = 32.dp)
    }
    val line1 = stringResource(R.string.hero_line1)
    val line2 = stringResource(R.string.hero_line2)
    Text(
        buildAnnotatedString {
            append(line1)
            withStyle(SpanStyle(color = colors.peachLight)) { append(line2) }
        },
        style = AppTheme.type.heroAmount.copy(fontSize = 24.sp, lineHeight = 28.sp),
        color = colors.onInverseCard,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        stringResource(R.string.hero_tagline),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onInverseMuted,
    )
}

@Composable
internal fun StepHero(title: String, subtitle: String, onBack: () -> Unit) {
    val colors = AppTheme.colors
    IconActionButton(AppIcons.Back, contentDescription = stringResource(DesignR.string.action_back), onClick = onBack)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = AppTheme.type.heroAmount.copy(fontSize = 22.sp, lineHeight = 28.sp),
            color = colors.onInverseCard,
            modifier = Modifier.semantics { heading() },
        )
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onInverseMuted)
    }
}

@Composable
internal fun FormTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = AppTheme.colors.ink)
}

@Composable
internal fun EmailField(state: TextFieldState, imeAction: ImeAction, onDone: () -> Unit = {}) {
    val label = stringResource(R.string.field_email)
    Column {
        FieldLabel(label)
        OutlinedTextField(
            shape = FieldShape,
            colors = fieldColors(),
            state = state,
            placeholder = { Text(stringResource(R.string.field_email_placeholder)) },
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = imeAction),
            onKeyboardAction = { if (imeAction == ImeAction.Done) onDone() else it() },
            modifier = Modifier.fillMaxWidth().labelledField(label),
        )
    }
}

@Composable
internal fun PasswordField(state: TextFieldState, label: String, onDone: () -> Unit, hint: String? = null) {
    var visible by remember { mutableStateOf(false) }
    Column {
        FieldLabel(label)
        OutlinedSecureTextField(
            shape = FieldShape,
            colors = fieldColors(),
            state = state,
            supportingText = hint?.let { { Text(it) } },
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) AppIcons.EyeOff else AppIcons.Eye,
                        contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                        modifier = Modifier.size(21.dp),
                    )
                }
            },
            textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            onKeyboardAction = { onDone() },
            modifier = Modifier.fillMaxWidth().labelledField(label),
        )
    }
}

/** White status bar icons while this screen shows, since it sits on violet. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = true }
    }
}
