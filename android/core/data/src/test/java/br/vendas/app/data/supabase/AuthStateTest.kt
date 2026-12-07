package br.vendas.app.data.supabase

import br.vendas.app.data.AuthState
import br.vendas.app.data.supabase.SupabaseAuthGateway.Companion.nextAuthState
import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthStateTest {

    @Test
    fun `starts loading until supabase answers`() {
        assertEquals(AuthState.LOADING, nextAuthState(AuthState.LOADING, SessionStatus.Initializing))
        assertEquals(AuthState.SIGNED_OUT, nextAuthState(AuthState.LOADING, SessionStatus.NotAuthenticated(isSignOut = false)))
    }

    @Test
    fun `going to the background keeps her signed in`() {
        assertEquals(AuthState.SIGNED_IN, nextAuthState(AuthState.SIGNED_IN, SessionStatus.Initializing))
        assertEquals(AuthState.SIGNED_OUT, nextAuthState(AuthState.SIGNED_OUT, SessionStatus.Initializing))
    }

    @Test
    fun `a session that could not be refreshed still counts as signed in`() {
        assertEquals(AuthState.SIGNED_IN, nextAuthState(AuthState.SIGNED_IN, SessionStatus.RefreshFailure(RefreshFailureCause.NetworkError(RuntimeException()))))
    }

    @Test
    fun `signing out leaves the app`() {
        assertEquals(AuthState.SIGNED_OUT, nextAuthState(AuthState.SIGNED_IN, SessionStatus.NotAuthenticated(isSignOut = true)))
    }
}
