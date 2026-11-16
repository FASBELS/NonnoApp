package pe.nonno.backend

// Uses the same rounded point as discovery and the volunteer's active search area.
// The outer query must alias the request as r. Bind the volunteer ID to the placeholder.
internal const val VOLUNTEER_PREVIEW_ACCESS = """
    EXISTS (
        SELECT 1 FROM request_discovery d
        JOIN volunteer_locations l ON l.volunteer_id = ?
        JOIN volunteer_profiles p ON p.user_id = l.volunteer_id
        WHERE d.id = r.id AND l.expires_at > now()
          AND NOT EXISTS (
              SELECT 1 FROM request_dismissals x WHERE x.request_id = d.id AND x.volunteer_id = l.volunteer_id
          )
          AND EXISTS (
              SELECT 1 FROM user_consents c WHERE c.user_id = l.volunteer_id
                AND c.purpose = 'LOCATION_SHARING' AND c.revoked_at IS NULL AND c.accepted_at <= now()
          )
          AND EXISTS (
              SELECT 1 FROM user_consents c WHERE c.user_id = r.owner_id
                AND c.purpose = 'LOCATION_SHARING' AND c.revoked_at IS NULL AND c.accepted_at <= now()
          )
          AND 6371.0088 * 2 * asin(sqrt(least(1.0, greatest(0.0,
              power(sin(radians(d.approximate_latitude - l.latitude) / 2), 2)
              + cos(radians(l.latitude)) * cos(radians(d.approximate_latitude))
              * power(sin(radians(d.approximate_longitude - l.longitude) / 2), 2)
          )))) <= p.service_radius_km
    )
"""
