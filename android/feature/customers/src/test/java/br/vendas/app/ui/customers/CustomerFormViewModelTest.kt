package br.vendas.app.ui.customers

import br.vendas.app.core.ui.R
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** The customer form: checking the fields, creating, editing, a repeated phone, and removing. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class CustomerFormViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeSalesRepository()

    private fun form(customerId: String? = null) = CustomerFormViewModel(repository, customerId, TestTexts)

    @Test
    fun `a new customer has nothing to load`() {
        val viewModel = form()

        assertFalse(viewModel.loading)
        assertEquals("", viewModel.name)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun `saving without a name or with a wrong phone shows both errors and saves nothing`() = runTest {
        val viewModel = form()
        viewModel.updateName("  ")
        viewModel.updatePhone("9999")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.name_required), viewModel.nameError)
        assertEquals(text(R.string.phone_invalid), viewModel.phoneError)
        assertFalse("createCustomer" in repository.calls)
        assertNull(viewModel.finished)
    }

    @Test
    fun `typing a valid value clears its error right away`() = runTest {
        val viewModel = form()
        viewModel.save()
        assertTrue(viewModel.nameError != null && viewModel.phoneError != null)

        viewModel.updateName("Ana")
        viewModel.updatePhone("21 9")
        assertNull(viewModel.nameError)
        assertEquals(text(R.string.phone_invalid), viewModel.phoneError)

        viewModel.updatePhone("21 99999-8888")
        assertNull(viewModel.phoneError)
    }

    @Test
    fun `a new customer is saved trimmed, with the phone in the international format`() = runTest {
        val viewModel = form()
        viewModel.updateName("  Ana Souza ")
        viewModel.updatePhone("(21) 99999-8888")
        viewModel.notes = "   "

        viewModel.save()
        assertTrue(viewModel.saving)
        advanceUntilIdle()

        val saved = repository.data.customers.single().customer
        assertEquals("Ana Souza", saved.name)
        assertEquals("+5521999998888", saved.phone)
        assertNull(saved.notes)
        assertEquals(saved.id, viewModel.finished)
        assertFalse(viewModel.saving)
    }

    @Test
    fun `a phone another customer already has is shown under the phone, with her name`() = runTest {
        repository.givenCustomer("Bia", phone = "+5521999998888")
        val viewModel = form()
        viewModel.updateName("Ana")
        viewModel.updatePhone("21 99999-8888")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.error_duplicate_phone_named, "Bia"), viewModel.phoneError)
        assertNull(viewModel.generalError)
        assertNull(viewModel.finished)
    }

    @Test
    fun `a save without internet shows the general error and keeps the form`() = runTest {
        val viewModel = form()
        viewModel.updateName("Ana")
        viewModel.updatePhone("21 99999-8888")

        repository.failNext = IOException("timeout")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.generalError)
        assertNull(viewModel.finished)
        assertFalse(viewModel.saving)
    }

    @Test
    fun `editing loads the customer with the phone formatted, and saving updates her`() = runTest {
        val ana = repository.givenCustomer("Ana", phone = "+5521999998888")
        val viewModel = form(ana.id)
        assertTrue(viewModel.loading)
        advanceUntilIdle()

        assertFalse(viewModel.loading)
        assertEquals("Ana", viewModel.name)
        assertEquals(PhoneNumbers.format("+5521999998888"), viewModel.phone)
        assertEquals("", viewModel.notes)

        viewModel.updateName("Ana Souza")
        viewModel.notes = "Paga no dia 10"
        viewModel.save()
        advanceUntilIdle()

        val saved = repository.data.customer(ana.id)
        assertEquals("Ana Souza", saved.name)
        assertEquals("Paga no dia 10", saved.notes)
        assertEquals(ana.id, viewModel.finished)
    }

    @Test
    fun `a customer that could not be loaded shows the reason, and loading again works`() = runTest {
        val ana = repository.givenCustomer("Ana")
        repository.failNext = IOException("no route to host")
        val viewModel = form(ana.id)
        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), viewModel.loadFailure)
        assertFalse(viewModel.loading)

        viewModel.load()
        advanceUntilIdle()

        assertNull(viewModel.loadFailure)
        assertEquals("Ana", viewModel.name)
    }

    @Test
    fun `removing a customer deactivates her and closes the form`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = form(ana.id)
        advanceUntilIdle()

        viewModel.remove()
        advanceUntilIdle()

        assertEquals("", viewModel.finished)
        assertFalse(repository.data.customers.single().active)
    }

    @Test
    fun `a removal that fails says why and keeps the form`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = form(ana.id)
        advanceUntilIdle()

        repository.failNext = IOException("timeout")
        viewModel.remove()
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.generalError)
        assertNull(viewModel.finished)
        assertFalse(viewModel.saving)
        assertTrue(repository.data.customers.single().active)
    }

    @Test
    fun `a new customer cannot be removed`() = runTest {
        val viewModel = form()

        viewModel.remove()
        advanceUntilIdle()

        assertFalse("deactivateCustomer" in repository.calls)
    }
}
