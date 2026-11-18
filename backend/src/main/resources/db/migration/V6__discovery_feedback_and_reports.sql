CREATE TABLE volunteer_locations (
    volunteer_id UUID PRIMARY KEY REFERENCES volunteer_profiles (user_id) ON DELETE CASCADE,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    shared_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT volunteer_locations_expiry_check CHECK (
        expires_at > shared_at AND expires_at <= shared_at + INTERVAL '24 hours'
    )
);
CREATE INDEX volunteer_locations_expiry_idx ON volunteer_locations (expires_at);

CREATE TABLE volunteer_interests (
    volunteer_id UUID NOT NULL REFERENCES volunteer_profiles (user_id) ON DELETE CASCADE,
    category TEXT NOT NULL CHECK (
        length(category) BETWEEN 1 AND 40 AND category = btrim(category)
    ),
    PRIMARY KEY (volunteer_id, category)
);
CREATE INDEX volunteer_interests_category_idx
    ON volunteer_interests (category, volunteer_id);

CREATE TABLE request_dismissals (
    volunteer_id UUID NOT NULL REFERENCES volunteer_profiles (user_id) ON DELETE CASCADE,
    request_id UUID NOT NULL REFERENCES requests (id) ON DELETE CASCADE,
    dismissed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (volunteer_id, request_id)
);
CREATE INDEX request_dismissals_request_idx ON request_dismissals (request_id);

CREATE INDEX requests_pending_location_idx ON requests (latitude, longitude)
    WHERE status = 'PENDIENTE';

CREATE VIEW request_discovery WITH (security_barrier = true) AS
SELECT id, category,
       round(latitude::numeric, 2)::DOUBLE PRECISION AS approximate_latitude,
       round(longitude::numeric, 2)::DOUBLE PRECISION AS approximate_longitude,
       created_at
FROM requests
WHERE status = 'PENDIENTE';

CREATE TABLE ratings (
    request_id UUID PRIMARY KEY REFERENCES requests (id) ON DELETE RESTRICT,
    elder_id UUID NOT NULL REFERENCES elder_profiles (user_id) ON DELETE RESTRICT,
    volunteer_id UUID NOT NULL REFERENCES volunteer_profiles (user_id) ON DELETE RESTRICT,
    score INTEGER NOT NULL CHECK (score BETWEEN 1 AND 5),
    comment TEXT CHECK (comment IS NULL OR length(comment) <= 1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ratings_volunteer_created_idx ON ratings (volunteer_id, created_at DESC);
CREATE INDEX ratings_elder_created_idx ON ratings (elder_id, created_at DESC);

CREATE FUNCTION validate_rating_request() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM requests
        WHERE id = NEW.request_id AND owner_id = NEW.elder_id
          AND volunteer_id = NEW.volunteer_id AND status = 'FINALIZADA'
    ) THEN
        RAISE EXCEPTION 'rating requires a completed request and its participants'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER ratings_completed_request_trigger
BEFORE INSERT OR UPDATE ON ratings
FOR EACH ROW EXECUTE FUNCTION validate_rating_request();

CREATE TABLE incident_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    reported_user_id UUID REFERENCES users (id) ON DELETE RESTRICT,
    request_id UUID REFERENCES requests (id) ON DELETE RESTRICT,
    reason TEXT NOT NULL CHECK (reason IN ('SAFETY', 'MISCONDUCT', 'OTHER')),
    description TEXT NOT NULL CHECK (
        length(description) BETWEEN 1 AND 2000 AND description = btrim(description)
    ),
    status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'REVIEWING', 'CLOSED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ,
    CONSTRAINT incident_reports_target_check CHECK (
        reported_user_id IS NOT NULL OR request_id IS NOT NULL
    ),
    CONSTRAINT incident_reports_resolved_check CHECK (
        (status = 'CLOSED' AND resolved_at IS NOT NULL AND resolved_at >= created_at) OR
        (status <> 'CLOSED' AND resolved_at IS NULL)
    )
);
CREATE INDEX incident_reports_status_created_idx
    ON incident_reports (status, created_at DESC);
CREATE INDEX incident_reports_reporter_created_idx
    ON incident_reports (reporter_id, created_at DESC);
CREATE INDEX incident_reports_reported_user_idx ON incident_reports (reported_user_id)
    WHERE reported_user_id IS NOT NULL;
CREATE INDEX incident_reports_request_idx ON incident_reports (request_id)
    WHERE request_id IS NOT NULL;
