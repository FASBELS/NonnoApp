package pe.nonno.backend.volunteers

import java.time.Instant
import java.util.UUID
import pe.nonno.backend.api.LocationBody
import pe.nonno.backend.identity.actor
import pe.nonno.backend.requests.Actor
import pe.nonno.backend.requests.RequestError
import pe.nonno.backend.requests.Role

data class NearbyQuery(
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double = 10.0,
    val category: String? = null,
    val limit: Int = 20,
    val offset: Int = 0,
)

data class NearbyRequest(
    val id: UUID,
    val category: String,
    val approximateLocation: LocationBody,
    val approximateDistanceKm: Double,
    val createdAt: Instant,
)

data class NearbyPage(val items: List<NearbyRequest>, val limit: Int, val offset: Int)

data class VolunteerRequestPreview(val description: String, val audioId: UUID?)

data class RatingInput(val score: Int, val comment: String? = null)

data class RatingBody(
    val requestId: UUID,
    val score: Int,
    val comment: String?,
    val createdAt: Instant,
)

data class RatingPage(val items: List<RatingBody>, val limit: Int, val offset: Int)

interface VolunteerRepository {
    fun preview(volunteerId: UUID, requestId: UUID): VolunteerRequestPreview? = null

    fun updateLocation(volunteerId: UUID, latitude: Double, longitude: Double, radiusKm: Double) {
        throw RequestError.Forbidden()
    }

    fun nearby(volunteerId: UUID, query: NearbyQuery): List<NearbyRequest>

    fun dismiss(volunteerId: UUID, requestId: UUID)

    fun rate(elderId: UUID, requestId: UUID, input: RatingInput): RatingBody

    fun ratings(volunteerId: UUID, limit: Int, offset: Int): List<RatingBody>

    fun ratingGiven(elderId: UUID, requestId: UUID): RatingBody?
}

class VolunteerService(private val repository: VolunteerRepository) {
    fun preview(actor: Actor, requestId: UUID): VolunteerRequestPreview {
        role(actor, Role.VOLUNTEER)
        return repository.preview(actor.id, requestId) ?: throw RequestError.Missing()
    }

    fun shareLocation(actor: Actor, query: NearbyQuery) {
        role(actor, Role.VOLUNTEER)
        if (
            !query.latitude.isFinite() ||
                query.latitude !in -90.0..90.0 ||
                !query.longitude.isFinite() ||
                query.longitude !in -180.0..180.0 ||
                !query.radiusKm.isFinite() ||
                query.radiusKm !in 1.0..100.0
        )
            throw RequestError.Invalid("invalid location or radius")
        repository.updateLocation(actor.id, query.latitude, query.longitude, query.radiusKm)
    }

    fun nearby(actor: Actor, query: NearbyQuery): NearbyPage {
        role(actor, Role.VOLUNTEER)
        if (
            !query.latitude.isFinite() ||
                query.latitude !in -90.0..90.0 ||
                !query.longitude.isFinite() ||
                query.longitude !in -180.0..180.0 ||
                !query.radiusKm.isFinite() ||
                query.radiusKm !in 1.0..100.0
        )
            throw RequestError.Invalid("invalid location or radius")
        page(query.limit, query.offset)
        val category = query.category?.trim()
        if (category != null && (category.isEmpty() || category.length > 40))
            throw RequestError.Invalid("invalid category")
        return NearbyPage(
            repository.nearby(actor.id, query.copy(category = category)),
            query.limit,
            query.offset,
        )
    }

    fun dismiss(actor: Actor, requestId: UUID) {
        role(actor, Role.VOLUNTEER)
        repository.dismiss(actor.id, requestId)
    }

    fun rate(actor: Actor, requestId: UUID, input: RatingInput): RatingBody {
        role(actor, Role.ELDER)
        val comment = input.comment?.trim()?.takeIf { it.isNotEmpty() }
        if (input.score !in 0..5 || (comment?.length ?: 0) > 1000)
            throw RequestError.Invalid("invalid rating")
        return repository.rate(actor.id, requestId, input.copy(comment = comment))
    }

    /** Calificación que el adulto mayor dio a esta solicitud; no se puede editar. */
    fun ratingGiven(actor: Actor, requestId: UUID): RatingBody {
        role(actor, Role.ELDER)
        return repository.ratingGiven(actor.id, requestId) ?: throw RequestError.Missing()
    }

    fun ratings(actor: Actor, limit: Int, offset: Int): RatingPage {
        role(actor, Role.VOLUNTEER)
        page(limit, offset)
        return RatingPage(repository.ratings(actor.id, limit, offset), limit, offset)
    }

    private fun role(actor: Actor, expected: Role) {
        if (actor.role != expected) throw RequestError.Forbidden()
    }

    private fun page(limit: Int, offset: Int) {
        if (limit !in 1..50 || offset !in 0..10000) throw RequestError.Invalid("invalid page")
    }
}
