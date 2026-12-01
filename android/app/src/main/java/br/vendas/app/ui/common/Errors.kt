package br.vendas.app.ui.common

import android.util.Log
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.DuplicateProductException
import br.vendas.app.data.EmailDeliveryException
import br.vendas.app.data.EmailNotConfirmedException
import br.vendas.app.data.InvalidCodeException
import br.vendas.app.data.InvalidEmailException
import br.vendas.app.data.ProviderDisabledException
import br.vendas.app.data.ReauthenticationNeededException
import br.vendas.app.data.SignUpClosedException
import br.vendas.app.data.TooManyRequestsException
import br.vendas.app.data.WeakPasswordException
import br.vendas.app.data.InvalidCredentialsException
import br.vendas.app.data.NotFoundException
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.isNetworkError
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.ui.login.GoogleSignInFailedException
import br.vendas.app.ui.login.NoGoogleAccountException

private const val TAG = "Vendas"

/** Turns an exception into a message for the person using the app (pt-BR). */
fun friendlyError(error: Throwable): String = when (error) {
    is DuplicatePhoneException -> error.existingCustomerName
        ?.let { "Este número de WhatsApp já é do cliente $it." }
        ?: "Este número de WhatsApp já é de outro cliente."
    is DuplicateProductException -> "Já existe um produto ativo com esse nome."
    is InvalidCredentialsException -> "E-mail ou senha incorretos."
    is EmailNotConfirmedException -> "Confirme seu e-mail com o código que enviamos."
    is InvalidCodeException -> "Código incorreto ou vencido. Confira o e-mail ou peça um novo."
    is WeakPasswordException -> "Senha fraca. Use pelo menos ${AuthGateway.MIN_PASSWORD_LENGTH} caracteres, misturando letras e números."
    is SignUpClosedException -> "Novos cadastros estão fechados no momento. Tente mais tarde."
    is TooManyRequestsException -> "Muitas tentativas seguidas. Aguarde alguns minutos e tente de novo."
    is NoGoogleAccountException -> "Nenhuma conta Google neste celular. Adicione uma nas configurações do Android ou use e-mail e senha."
    is GoogleSignInFailedException -> "Não foi possível entrar com Google (erro ${error.code}). Tente de novo ou use e-mail e senha."
    is ReauthenticationNeededException -> "Por segurança, saia e entre de novo na conta antes de trocar a senha."
    is ProviderDisabledException -> "Entrar com Google ainda não está disponível. Use e-mail e senha."
    is InvalidEmailException -> "E-mail inválido. Confira o endereço."
    is EmailDeliveryException -> "Não conseguimos enviar o e-mail para esse endereço agora. Tente mais tarde."
    is PurchaseHasPaymentsException -> "Remova os pagamentos desta compra antes de cancelá-la."
    is PaymentExceedsOpenAmountException -> error.openAmount
        ?.let { "O valor é maior que o total em aberto (${it.format()})." }
        ?: "O valor é maior que o total em aberto."
    is NotFoundException -> "Registro não encontrado. Ele pode ter sido removido."
    else -> if (error.isNetworkError()) {
        "Sem conexão com a internet. Verifique e tente de novo."
    } else {
        Log.e(TAG, "Unexpected error", error)
        "Algo deu errado. Tente de novo."
    }
}
