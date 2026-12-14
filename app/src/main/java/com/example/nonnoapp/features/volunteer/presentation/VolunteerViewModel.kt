package com.example.nonnoapp.features.volunteer.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.domain.VolunteerException
import com.example.nonnoapp.features.volunteer.domain.VolunteerFailure
import com.example.nonnoapp.features.volunteer.domain.VolunteerRepository
import com.example.nonnoapp.features.volunteer.domain.VolunteerRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VolunteerState(
    val items: List<VolunteerRequest> = emptyList(),
    val selected: VolunteerRequest? = null,
    val assigned: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val area: SearchArea? = null,
)

class VolunteerViewModel(private val repository: VolunteerRepository) : ViewModel() {
    private val mutable = MutableStateFlow(VolunteerState())
    val state = mutable.asStateFlow()

    fun searchArea(area: SearchArea, radius: String, category: String) {
        if (mutable.value.busy) return
        search(area.latitude.toString(), area.longitude.toString(), radius, category)
    }

    fun search(latitude: String, longitude: String, radius: String, category: String) {
        if (mutable.value.busy) return
        val lat = latitude.toDoubleOrNull()
        val lon = longitude.toDoubleOrNull()
        val km = radius.toDoubleOrNull()
        if (
            lat == null ||
                !lat.isFinite() ||
                lat !in -90.0..90.0 ||
                lon == null ||
                !lon.isFinite() ||
                lon !in -180.0..180.0 ||
                km == null ||
                !km.isFinite() ||
                km !in 1.0..100.0 ||
                category.trim().length > 40
        ) {
            mutable.value =
                mutable.value.copy(
                    error =
                        "Elige una zona válida, un radio entre 1 y 100 km y una categoría de hasta 40 caracteres.",
                )
            return
        }
        mutable.value =
            mutable.value.copy(
                area = SearchArea(lat, lon, km, category.trim()),
                assigned = false,
                selected = null,
                items = emptyList(),
            )
        refresh()
    }

    fun showAssigned() {
        if (mutable.value.busy) return
        mutable.value = mutable.value.copy(assigned = true, selected = null, items = emptyList())
        refresh()
    }

    fun showDiscoveryWithoutArea() {
        if (!mutable.value.busy) {
            mutable.value =
                mutable.value.copy(
                    assigned = false,
                    selected = null,
                    items = emptyList(),
                    error = null,
                )
        }
    }

    fun refresh() = operation {
        val current = mutable.value
        val items =
            if (current.assigned) repository.assigned()
            else current.area?.let { repository.nearby(it) }.orEmpty()
        mutable.value = mutable.value.copy(items = items)
    }

    /** Actualiza en vivo "Mis tareas" y el detalle abierto, sin mostrar errores. */
    suspend fun refreshLive() {
        val current = mutable.value
        if (current.busy) return
        try {
            val selected = current.selected
            if (selected != null) {
                if (!current.assigned) return
                val fresh = repository.detail(selected.id)
                if (mutable.value === current) mutable.value = current.copy(selected = fresh)
            } else if (current.assigned) {
                val items = repository.assigned()
                if (mutable.value === current) mutable.value = current.copy(items = items)
            } else refreshDiscovery()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {}
    }

    suspend fun refreshDiscovery() {
        val current = mutable.value
        val area = current.area ?: return
        if (current.assigned || current.selected != null || current.busy)
            return
        try {
            val items = repository.refreshNearby(area)
            // Un error anterior ya no bloquea las actualizaciones: al recuperar la conexión se limpia.
            if (mutable.value === current) mutable.value = current.copy(items = items, error = null)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: VolunteerException) {
            if (
                (error.reason == VolunteerFailure.SESSION_EXPIRED ||
                    error.reason == VolunteerFailure.ACCESS_DENIED) && mutable.value === current
            ) {
                mutable.value = current.copy(items = emptyList(), error = error.message)
            }
        } catch (_: Exception) {}
    }

    fun open(request: VolunteerRequest) = operation {
        val selected =
            if (mutable.value.assigned) repository.detail(request.id)
            else repository.preview(request)
        mutable.value = mutable.value.copy(selected = selected)
    }

    fun back() {
        if (!mutable.value.busy) mutable.value = mutable.value.copy(selected = null, error = null)
    }

    fun accept() = operation {
        val id = mutable.value.selected?.id ?: return@operation
        val accepted =
            try {
                repository.accept(id)
            } catch (error: VolunteerException) {
                if (
                    error.reason == VolunteerFailure.REQUEST_CONFLICT ||
                        error.reason == VolunteerFailure.REQUEST_UNAVAILABLE
                ) {
                    mutable.value =
                        mutable.value.copy(
                            selected = null,
                            items = mutable.value.items.filterNot { it.id == id },
                        )
                }
                throw error
            }

        mutable.value =
            mutable.value.copy(selected = accepted, assigned = true, items = listOf(accepted))
        val assigned = repository.assigned()
        mutable.value = mutable.value.copy(items = assigned)
    }

    fun release() = operation {
        val task = mutable.value.selected ?: return@operation
        if (!mutable.value.assigned || task.status != "ACEPTADA") return@operation
        try {
            repository.release(task.id)
        } catch (error: VolunteerException) {
            if (error.reason == VolunteerFailure.REQUEST_CONFLICT) {
                mutable.value = mutable.value.copy(selected = null, items = repository.assigned())
            }
            throw error
        }
        mutable.value = mutable.value.copy(
            selected = null,
            items = mutable.value.items.filterNot { it.id == task.id },
        )
    }

    fun dismiss() = operation {
        val id = mutable.value.selected?.id ?: return@operation
        repository.dismiss(id)
        mutable.value =
            mutable.value.copy(
                selected = null,
                items = mutable.value.items.filterNot { it.id == id },
            )
    }

    private fun operation(block: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.value = mutable.value.copy(busy = true, error = null)
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutable.value =
                    mutable.value.copy(
                        error =
                            if (error is VolunteerException) error.message
                            else "No se pudo conectar. Revisa tu conexión e inténtalo nuevamente.",
                    )
            } finally {
                mutable.value = mutable.value.copy(busy = false)
            }
        }
    }
}
