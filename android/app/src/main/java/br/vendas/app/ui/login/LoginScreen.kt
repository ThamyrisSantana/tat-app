package br.vendas.app.ui.login

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.AuthGateway
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.BrandWatermark
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(private val auth: AuthGateway) : ViewModel() {
    val email = TextFieldState()
    val password = TextFieldState()
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    fun submit() {
        val emailText = email.text.toString()
        val passwordText = password.text.toString()
        if (emailText.isBlank() || passwordText.isBlank()) {
            error = "Preencha o e-mail e a senha."
            return
        }
        busy = true
        error = null
        viewModelScope.launch {
            try {
                auth.signIn(emailText, passwordText)
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                busy = false
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(viewModel: LoginViewModel = hiltViewModel()) {
    var showPassword by remember { mutableStateOf(false) }
    val colors = AppTheme.colors
    LightStatusBarIcons()
    // The keyboard shrinks the screen; the form then scrolls into view above it.
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.inverseCard).imePadding()) {
        val scroll = rememberScrollState()
        val keyboardOpen = WindowInsets.isImeVisible
        LaunchedEffect(keyboardOpen, scroll.maxValue) {
            if (keyboardOpen) scroll.animateScrollTo(scroll.maxValue)
        }
        BrandWatermark(Modifier.align(Alignment.TopEnd).offset(x = 150.dp, y = (-90).dp), size = 420.dp, alpha = 0.12f)
        // Fills the screen so the white sheet sits at the bottom, and scrolls when the keyboard is open.
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .heightIn(min = maxHeight),
        ) {
            Column(
                Modifier.statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 56.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(colors.card), contentAlignment = Alignment.Center) {
                    BrandLogo(height = 60.dp)
                }
                Text(
                    buildAnnotatedString {
                        append("Você cuida\ndas clientes.\n")
                        withStyle(SpanStyle(color = colors.peachLight)) { append("O TAT cuida\ndo negócio.") }
                    },
                    style = AppTheme.type.heroAmount.copy(fontSize = 32.sp, lineHeight = 36.sp),
                    color = colors.onInverseCard,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Vendas, clientes, cobranças e lucro.\nTudo num lugar só.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onInverseMuted,
                )
            }
            Spacer(Modifier.weight(1f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(colors.card)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Entrar", style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = colors.ink)
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    state = viewModel.email,
                    label = { Text("E-mail") },
                    placeholder = { Text("voce@email.com") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedSecureTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    state = viewModel.password,
                    label = { Text("Senha") },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) AppIcons.EyeOff else AppIcons.Eye,
                                contentDescription = if (showPassword) "Esconder senha" else "Mostrar senha",
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    },
                    textObfuscationMode = if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                    onKeyboardAction = { viewModel.submit() },
                    modifier = Modifier.fillMaxWidth(),
                )
                viewModel.error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = colors.dangerText)
                }
                PrimaryButton(
                    text = if (viewModel.busy) "Entrando..." else "Entrar",
                    onClick = viewModel::submit,
                    enabled = !viewModel.busy,
                    dark = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 56.dp),
                )
            }
        }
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
