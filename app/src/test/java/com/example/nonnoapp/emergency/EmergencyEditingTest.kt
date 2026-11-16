package com.example.nonnoapp.emergency

import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.ui.*
import com.example.nonnoapp.emergency.telephony.FakeSimLineProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class EmergencyEditingTest {
    @Test fun savingIsNotConfirmedUntilRepositoryFinishesAndDuplicateClickIsIgnored() = runBlocking {
        val base = EmergencyContainer.fake()
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val repository = object : EmergencyRepository by base.repository {
            override suspend fun saveConfiguration(configuration: ConfiguracionAlerta): ResultadoEdicion {
                calls++; gate.await(); return base.repository.saveConfiguration(configuration)
            }
        }
        val vm = EmergencyViewModel(EmergencyContainer(repository, base.alertEngine, base.simLineProvider, base.callHelper, true),
            CoroutineScope(Dispatchers.Unconfined))
        vm.saveConfiguration("Ayuda", "Casa")
        assertEquals(EmergencyEditState.Saving, vm.configurationEdit.value)
        assertNull(repository.configuration.first())
        vm.saveConfiguration("Otro mensaje", "Otro lugar")
        assertEquals(1, calls)
        gate.complete(Unit)
        yield()
        assertEquals(EmergencyEditState.Saved, vm.configurationEdit.value)
        assertEquals("Ayuda", repository.configuration.first()!!.mensaje)
    }

    @Test fun persistenceExceptionShowsAnErrorAndAllowsRetry() = runBlocking {
        val base = EmergencyContainer.fake()
        var fail = true
        val repository = object : EmergencyRepository by base.repository {
            override suspend fun saveConfiguration(configuration: ConfiguracionAlerta): ResultadoEdicion {
                if (fail) throw IllegalStateException("Storage unavailable")
                return base.repository.saveConfiguration(configuration)
            }
        }
        val vm = EmergencyViewModel(EmergencyContainer(repository, base.alertEngine, base.simLineProvider, base.callHelper, true),
            CoroutineScope(Dispatchers.Unconfined))
        vm.saveConfiguration("Ayuda", "Casa")
        assertTrue(vm.configurationEdit.value is EmergencyEditState.Error)
        assertNotNull(vm.errorMessage.value)
        assertNull(repository.configuration.first())
        fail = false
        vm.saveConfiguration("Ayuda", "Casa")
        assertEquals(EmergencyEditState.Saved, vm.configurationEdit.value)
    }

    @Test fun invalidPhoneAndSelectedEmptyGroupAreRejected() = runBlocking {
        val base = EmergencyContainer.fake()
        val vm = EmergencyViewModel(base, CoroutineScope(Dispatchers.Unconfined))
        vm.saveContact("María", "123", true)
        assertTrue(vm.contactEdit.value is EmergencyEditState.Error)
        assertTrue(base.repository.contacts.first().isEmpty())
        vm.saveGroup("Familia", emptySet(), true)
        assertTrue(vm.groupEdit.value is EmergencyEditState.Error)
        assertTrue(base.repository.groups.first().isEmpty())
        vm.saveGroup("Familia", emptySet(), false)
        assertEquals(EmergencyEditState.Saved, vm.groupEdit.value)
    }

    @Test fun checkOnlyValidatesConfigurationWithoutCreatingAnAlert() = runBlocking {
        val base = EmergencyContainer.fake()
        val vm = EmergencyViewModel(base, CoroutineScope(Dispatchers.Unconfined))
        vm.checkConfiguration()
        assertTrue(vm.configurationCheck.value!!.contains("Falta revisar"))
        vm.saveContact("María", "987654321", true, "maria")
        vm.saveGroup("Familia", setOf("maria"), true)
        vm.saveConfiguration("Ayuda", "Casa")
        (base.simLineProvider as FakeSimLineProvider).simulate(EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true))
        vm.checkConfiguration()
        assertTrue(vm.configurationCheck.value!!.startsWith("Configuración completa"))
        assertFalse(vm.checking.value)
        assertTrue(base.repository.history.first().isEmpty())
        assertNull(base.alertEngine.state.value.alerta)
    }

    @Test fun preparationDistinguishesIncompleteDraftAndExcludedContacts() {
        val c = ContactoEmergencia("m", "María", "987654321", true)
        val state = EmergencyUiState(contacts = listOf(c), configuration = ConfiguracionAlerta("", "Casa"))
        assertFalse(state.preparationSteps().first().complete)
        assertFalse(state.preparationSteps()[1].complete)
        assertTrue(recipientExplanation(c, emptyList()).contains("grupo seleccionado"))
    }
}
