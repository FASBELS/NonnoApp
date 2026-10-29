package com.example.nonnoapp.volunteer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DemoVolunteerRepositoryTest {
    private val area = SearchArea(-12.0464, -77.0428)

    @Test fun discoveryHidesPrivateDescriptionAndFiltersAreaAndCategory() = runBlocking {
        val repository = DemoVolunteerRepository()
        assertTrue(repository.nearby(area).all { it.description == null })
        assertEquals(1, repository.nearby(area.copy(category = "compras")).size)
        assertTrue(repository.nearby(area.copy(latitude = 0.0, longitude = 0.0)).isEmpty())
        try {
            repository.detail("demo-compras")
            fail("Private detail must be hidden before acceptance")
        } catch (error: VolunteerApiException) { assertEquals(404, error.statusCode) }
    }

    @Test fun acceptanceMovesRequestToAssignedAndRevealsDetail() = runBlocking {
        val repository = DemoVolunteerRepository()
        val accepted = repository.accept("demo-compras")
        assertEquals("ACEPTADA", accepted.status)
        assertNotNull(accepted.description)
        assertEquals(1, repository.assigned().size)
        assertFalse(repository.nearby(area).any { it.id == accepted.id })
        assertEquals(accepted, repository.detail(accepted.id))
        try {
            repository.accept(accepted.id)
            fail("A second acceptance must conflict")
        } catch (error: VolunteerApiException) { assertEquals(409, error.statusCode) }
    }

    @Test fun dismissalIsLocalAndIdempotent() = runBlocking {
        val repository = DemoVolunteerRepository()
        repository.dismiss("demo-compras")
        repository.dismiss("demo-compras")
        assertFalse(repository.nearby(area).any { it.id == "demo-compras" })
        assertTrue(repository.assigned().isEmpty())
        assertTrue(DemoVolunteerRepository().nearby(area).any { it.id == "demo-compras" })
    }

    @Test fun choosingDemoAreaMovesOnlyPendingRequestsAndKeepsAssignedLocation() = runBlocking {
        val repository = DemoVolunteerRepository()
        val accepted = repository.accept("demo-compras")
        val newArea = SearchArea(-16.4, -71.53)
        repository.movePendingDemoTo(newArea)
        assertEquals(accepted, repository.detail(accepted.id))
        val pending = repository.nearby(newArea).single()
        assertEquals("demo-compania", pending.id)
        assertNull(pending.description)
        assertTrue(requireNotNull(pending.distanceKm) < newArea.radiusKm)
        assertEquals(pending.latitude * 100, kotlin.math.round(pending.latitude * 100), 0.000001)
    }
}
