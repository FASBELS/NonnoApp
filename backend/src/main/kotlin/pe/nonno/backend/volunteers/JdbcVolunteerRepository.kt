package pe.nonno.backend.volunteers

import java.sql.Connection
import java.sql.ResultSet
import java.util.UUID
import pe.nonno.backend.api.LocationBody
import pe.nonno.backend.requests.RequestError

class JdbcVolunteerRepository(private val connect: () -> Connection) : VolunteerRepository {
    override fun preview(volunteerId: UUID, requestId: UUID): VolunteerRequestPreview? =
        connect().use { db ->
            db.prepareStatement(
                    """SELECT r.description, n.file_id FROM requests r
            LEFT JOIN request_voice_notes n ON n.request_id = r.id
            WHERE r.id = ? AND $VOLUNTEER_PREVIEW_ACCESS""",
                )
                .use { statement ->
                    statement.setObject(1, requestId)
                    statement.setObject(2, volunteerId)
                    statement.executeQuery().use { rows ->
                        if (rows.next())
                            VolunteerRequestPreview(
                                rows.getString("description"),
                                rows.getObject("file_id", UUID::class.java),
                            )
                        else null
                    }
                }
        }

    override fun updateLocation(
        volunteerId: UUID,
        latitude: Double,
        longitude: Double,
        radiusKm: Double,
    ) =
        connect().use { db ->
            if (!consented(db, volunteerId)) throw RequestError.Forbidden()
            db.autoCommit = false
            try {
                db.prepareStatement(
                        """INSERT INTO volunteer_locations(volunteer_id,latitude,longitude,expires_at) VALUES (?,?,?,now()+interval '2 hours')
                ON CONFLICT(volunteer_id) DO UPDATE SET latitude=excluded.latitude,longitude=excluded.longitude,shared_at=now(),expires_at=excluded.expires_at""",
                    )
                    .use {
                        it.setObject(1, volunteerId)
                        it.setDouble(2, latitude)
                        it.setDouble(3, longitude)
                        it.executeUpdate()
                    }
                db.prepareStatement(
                        "UPDATE volunteer_profiles SET service_radius_km=?,availability='AVAILABLE',updated_at=now() WHERE user_id=?",
                    )
                    .use {
                        it.setDouble(1, radiusKm)
                        it.setObject(2, volunteerId)
                        it.executeUpdate()
                    }
                db.commit()
            } catch (e: Exception) {
                db.rollback()
                throw e
            }
        }

    override fun nearby(volunteerId: UUID, query: NearbyQuery): List<NearbyRequest> =
        connect().use { db ->
            if (!consented(db, volunteerId)) throw RequestError.Forbidden()

            val sql =
                """
                WITH nearby AS (
                  SELECT d.*, 6371.0088 * 2 * asin(sqrt(least(1.0, greatest(0.0,
                    power(sin(radians(d.approximate_latitude - ?) / 2), 2) +
                    cos(radians(?)) * cos(radians(d.approximate_latitude)) *
                    power(sin(radians(d.approximate_longitude - ?) / 2), 2))))) AS distance
                  FROM request_discovery d JOIN requests r ON r.id = d.id
                  WHERE NOT EXISTS (SELECT 1 FROM request_dismissals x WHERE x.request_id = d.id AND x.volunteer_id = ?)
                    AND (? IS NULL OR d.category = ?)
                    AND EXISTS (SELECT 1 FROM user_consents c WHERE c.user_id = r.owner_id
                      AND c.purpose = 'LOCATION_SHARING' AND c.revoked_at IS NULL
                      AND c.accepted_at <= now())
                ) SELECT * FROM nearby WHERE distance <= ? ORDER BY distance, created_at DESC, id LIMIT ? OFFSET ?
                """
                    .trimIndent()
            db.prepareStatement(sql).use { statement ->
                statement.setDouble(1, query.latitude)
                statement.setDouble(2, query.latitude)
                statement.setDouble(3, query.longitude)
                statement.setObject(4, volunteerId)
                statement.setObject(5, query.category, java.sql.Types.VARCHAR)
                statement.setString(6, query.category)
                statement.setDouble(7, query.radiusKm)
                statement.setInt(8, query.limit)
                statement.setInt(9, query.offset)
                statement.executeQuery().use { rows ->
                    buildList {
                        while (rows.next()) add(
                            NearbyRequest(
                                rows.getObject("id", UUID::class.java),
                                rows.getString("category"),
                                LocationBody(
                                    rows.getDouble("approximate_latitude"),
                                    rows.getDouble("approximate_longitude"),
                                ),
                                rows.getDouble("distance"),
                                rows.getTimestamp("created_at").toInstant(),
                            ),
                        )
                    }
                }
            }
        }

    override fun dismiss(volunteerId: UUID, requestId: UUID) =
        connect().use { db ->
            db.autoCommit = false
            try {
                db.prepareStatement("SELECT status FROM requests WHERE id = ? FOR UPDATE").use { s
                    ->
                    s.setObject(1, requestId)
                    s.executeQuery().use { rows ->
                        if (!rows.next()) throw RequestError.Missing()
                        if (rows.getString(1) != "PENDIENTE")
                            throw RequestError.Conflict("request is not pending")
                    }
                }
                db.prepareStatement(
                        "INSERT INTO request_dismissals (volunteer_id, request_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    )
                    .use { s ->
                        s.setObject(1, volunteerId)
                        s.setObject(2, requestId)
                        s.executeUpdate()
                    }
                db.commit()
            } catch (error: Exception) {
                db.rollback()
                throw error
            }
        }

    override fun rate(elderId: UUID, requestId: UUID, input: RatingInput): RatingBody =
        connect().use { db ->
            db.autoCommit = false
            try {
                val volunteerId =
                    db.prepareStatement(
                            "SELECT owner_id, volunteer_id, status FROM requests WHERE id = ? FOR UPDATE",
                        )
                        .use { s ->
                            s.setObject(1, requestId)
                            s.executeQuery().use { r ->
                                if (
                                    !r.next() ||
                                        r.getObject("owner_id", UUID::class.java) != elderId
                                )
                                    throw RequestError.Missing()
                                if (r.getString("status") != "FINALIZADA")
                                    throw RequestError.Conflict("request must be completed")
                                r.getObject("volunteer_id", UUID::class.java)
                            }
                        }
                val inserted =
                    db.prepareStatement(
                            """INSERT INTO ratings (request_id, elder_id, volunteer_id, score, comment)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT (request_id) DO NOTHING""",
                        )
                        .use { s ->
                            s.setObject(1, requestId)
                            s.setObject(2, elderId)
                            s.setObject(3, volunteerId)
                            s.setInt(4, input.score)
                            s.setString(5, input.comment)
                            s.executeUpdate()
                        }
                if (inserted == 0) throw RequestError.Conflict("request already rated")
                val rating =
                    db.prepareStatement(
                            "SELECT request_id, score, comment, created_at FROM ratings WHERE request_id = ?",
                        )
                        .use { s ->
                            s.setObject(1, requestId)
                            s.executeQuery().use { r ->
                                r.next()
                                r.rating()
                            }
                        }
                db.commit()
                rating
            } catch (error: Exception) {
                db.rollback()
                throw error
            }
        }

    override fun ratingGiven(elderId: UUID, requestId: UUID): RatingBody? =
        connect().use { db ->
            db.prepareStatement(
                    "SELECT request_id, score, comment, created_at FROM ratings WHERE request_id = ? AND elder_id = ?",
                )
                .use { s ->
                    s.setObject(1, requestId)
                    s.setObject(2, elderId)
                    s.executeQuery().use { r -> if (r.next()) r.rating() else null }
                }
        }

    override fun ratings(volunteerId: UUID, limit: Int, offset: Int): List<RatingBody> =
        connect().use { db ->
            db.prepareStatement(
                    "SELECT request_id, score, comment, created_at FROM ratings WHERE volunteer_id = ? ORDER BY created_at DESC, request_id LIMIT ? OFFSET ?",
                )
                .use { s ->
                    s.setObject(1, volunteerId)
                    s.setInt(2, limit)
                    s.setInt(3, offset)
                    s.executeQuery().use { rows ->
                        buildList { while (rows.next()) add(rows.rating()) }
                    }
                }
        }

    private fun consented(db: Connection, id: UUID): Boolean =
        db.prepareStatement(
                """SELECT 1 FROM user_consents
        WHERE user_id = ? AND purpose = 'LOCATION_SHARING' AND revoked_at IS NULL AND accepted_at <= now() LIMIT 1""",
            )
            .use { s ->
                s.setObject(1, id)
                s.executeQuery().use { it.next() }
            }

    private fun ResultSet.rating() =
        RatingBody(
            getObject("request_id", UUID::class.java),
            getInt("score"),
            getString("comment"),
            getTimestamp("created_at").toInstant(),
        )
}
