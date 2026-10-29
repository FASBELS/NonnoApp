package pe.nonno.backend

import pe.nonno.backend.requests.Actor
import pe.nonno.backend.requests.RequestError
import pe.nonno.backend.requests.Role
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VolunteerServiceTest {
    private val volunteer = Actor(UUID.randomUUID(), Role.VOLUNTEER)
    private val elder = Actor(UUID.randomUUID(), Role.ELDER)
    private var calls = 0
    private val repository = object : VolunteerRepository {
        override fun nearby(volunteerId: UUID, query: NearbyQuery): List<NearbyRequest> {
            calls++
            assertEquals("compras", query.category)
            return emptyList()
        }
        override fun dismiss(volunteerId: UUID, requestId: UUID) { calls++ }
        override fun rate(elderId: UUID, requestId: UUID, input: RatingInput): RatingBody {
            calls++
            return RatingBody(requestId, input.score, input.comment, Instant.EPOCH)
        }
        override fun ratings(volunteerId: UUID, limit: Int, offset: Int): List<RatingBody> { calls++; return emptyList() }
    }
    private val service = VolunteerService(repository)

    @Test fun rolesAreCheckedBeforeAccessingData() {
        assertFailsWith<RequestError.Forbidden> { service.nearby(elder, NearbyQuery(0.0, 0.0)) }
        assertFailsWith<RequestError.Forbidden> { service.dismiss(elder, UUID.randomUUID()) }
        assertFailsWith<RequestError.Forbidden> { service.rate(volunteer, UUID.randomUUID(), RatingInput(5)) }
        assertFailsWith<RequestError.Forbidden> { service.ratings(elder, 20, 0) }
        assertEquals(0, calls)
    }
    @Test fun invalidSearchNeverReachesRepository() {
        listOf(NearbyQuery(Double.NaN, 0.0), NearbyQuery(91.0, 0.0), NearbyQuery(0.0, 181.0),
            NearbyQuery(0.0, 0.0, Double.POSITIVE_INFINITY), NearbyQuery(0.0, 0.0, 0.5),
            NearbyQuery(0.0, 0.0, limit = 51), NearbyQuery(0.0, 0.0, offset = -1),
            NearbyQuery(0.0, 0.0, category = " ")).forEach { query ->
            assertFailsWith<RequestError.Invalid> { service.nearby(volunteer, query) }
        }
        assertEquals(0, calls)
        service.nearby(volunteer, NearbyQuery(-12.0, -77.0, category = " compras "))
        assertEquals(1, calls)
    }
    @Test fun ratingValidationAndNormalization() {
        listOf(RatingInput(0), RatingInput(6), RatingInput(5, "x".repeat(1001))).forEach {
            assertFailsWith<RequestError.Invalid> { service.rate(elder, UUID.randomUUID(), it) }
        }
        assertEquals(0, calls)
        assertEquals("Gracias", service.rate(elder, UUID.randomUUID(), RatingInput(5, " Gracias ")).comment)
        assertEquals(null, service.rate(elder, UUID.randomUUID(), RatingInput(4, "  ")).comment)
    }
}
