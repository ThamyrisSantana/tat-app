package br.vendas.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.AuthGateway
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandFooter
import br.vendas.app.ui.design.BrandLogo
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

@Composable
fun LoginScreen(viewModel: LoginViewModel = hiltViewModel()) {
    var showPassword by remember { mutableStateOf(false) }
    val colors = AppTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.canvas)) {
        // Fills the screen so the footer sits at the bottom, and scrolls when the keyboard is open.
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 64.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandLogo(height = 64.dp, withTagline = true)
                Text(
                    "Que bom te ver",
                    style = AppTheme.type.pageTitle.copy(fontSize = 30.sp, lineHeight = 36.sp),
                    color = colors.inverseCard,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 36.dp).semantics { heading() },
                )
                Text(
                    "Entre com o e-mail e a senha da loja",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    state = viewModel.email,
                    label = { Text("E-mail") },
                    leadingIcon = { Icon(AppIcons.Mail, contentDescription = null, modifier = Modifier.size(21.dp)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedSecureTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    state = viewModel.password,
                    label = { Text("Senha") },
                    leadingIcon = { Icon(AppIcons.Lock, contentDescription = null, modifier = Modifier.size(21.dp)) },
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
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.dangerText)
                }
                PrimaryButton(
                    text = if (viewModel.busy) "Entrando..." else "Entrar",
                    onClick = viewModel::submit,
                    enabled = !viewModel.busy,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 54.dp),
                )
            }
            Spacer(Modifier.weight(1f).heightIn(min = 32.dp))
            BrandFooter(Modifier.navigationBarsPadding())
        }
    }
}
