CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role TEXT NOT NULL CHECK (role IN ('ELDER', 'VOLUNTEER')),
    status TEXT NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'MIGRATED')),
    display_name TEXT NOT NULL CHECK (
        length(display_name) BETWEEN 1 AND 120 AND display_name = btrim(display_name)
    ),
    email TEXT CHECK (email IS NULL OR (email = btrim(email) AND position('@' IN email) > 1)),
    phone_e164 TEXT CHECK (phone_e164 IS NULL OR phone_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    password_hash TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT users_credentials_check CHECK (
        status = 'MIGRATED' OR
        (password_hash IS NOT NULL AND length(password_hash) >= 20 AND
         (email IS NOT NULL OR phone_e164 IS NOT NULL))
    ),
    CONSTRAINT users_id_role_unique UNIQUE (id, role)
);

CREATE UNIQUE INDEX users_email_unique_idx ON users (lower(email)) WHERE email IS NOT NULL;
CREATE UNIQUE INDEX users_phone_unique_idx ON users (phone_e164) WHERE phone_e164 IS NOT NULL;

CREATE TABLE elder_profiles (
    user_id UUID PRIMARY KEY,
    role TEXT NOT NULL DEFAULT 'ELDER' CHECK (role = 'ELDER'),
    reminder_interval_minutes INTEGER NOT NULL DEFAULT 120
        CHECK (reminder_interval_minutes BETWEEN 15 AND 10080),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT elder_profiles_user_role_fk FOREIGN KEY (user_id, role)
        REFERENCES users (id, role) ON DELETE CASCADE
);

CREATE TABLE volunteer_profiles (
    user_id UUID PRIMARY KEY,
    role TEXT NOT NULL DEFAULT 'VOLUNTEER' CHECK (role = 'VOLUNTEER'),
    bio TEXT CHECK (bio IS NULL OR length(bio) <= 500),
    declared_identity_at TIMESTAMPTZ,
    availability TEXT NOT NULL DEFAULT 'OFFLINE'
        CHECK (availability IN ('OFFLINE', 'AVAILABLE', 'BUSY')),
    service_radius_km NUMERIC(4,1) NOT NULL DEFAULT 10.0
        CHECK (service_radius_km BETWEEN 1 AND 100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT volunteer_profiles_user_role_fk FOREIGN KEY (user_id, role)
        REFERENCES users (id, role) ON DELETE CASCADE
);

CREATE TABLE user_consents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    purpose TEXT NOT NULL CHECK (purpose IN ('DATA_PROCESSING', 'LOCATION_SHARING')),
    document_version TEXT NOT NULL CHECK (
        length(document_version) BETWEEN 1 AND 40 AND document_version = btrim(document_version)
    ),
    accepted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at TIMESTAMPTZ,
    CONSTRAINT user_consents_revocation_check CHECK (
        revoked_at IS NULL OR revoked_at >= accepted_at
    )
);
CREATE INDEX user_consents_user_purpose_idx
    ON user_consents (user_id, purpose, accepted_at DESC);

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    refresh_token_hash TEXT NOT NULL UNIQUE CHECK (refresh_token_hash ~ '^[0-9a-f]{64}$'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT auth_sessions_time_check CHECK (
        expires_at > created_at AND (revoked_at IS NULL OR revoked_at >= created_at)
    )
);
CREATE INDEX auth_sessions_user_active_idx ON auth_sessions (user_id, expires_at)
    WHERE revoked_at IS NULL;

INSERT INTO users (id, role, status, display_name)
SELECT DISTINCT owner_id, 'ELDER', 'MIGRATED', 'Cuenta anterior' FROM requests
ON CONFLICT (id) DO NOTHING;

INSERT INTO users (id, role, status, display_name)
SELECT DISTINCT volunteer_id, 'VOLUNTEER', 'MIGRATED', 'Cuenta anterior'
FROM requests WHERE volunteer_id IS NOT NULL
ON CONFLICT (id) DO NOTHING;

INSERT INTO elder_profiles (user_id)
SELECT DISTINCT owner_id FROM requests;

INSERT INTO volunteer_profiles (user_id)
SELECT DISTINCT volunteer_id FROM requests WHERE volunteer_id IS NOT NULL;

ALTER TABLE requests
    ADD CONSTRAINT requests_owner_profile_fk FOREIGN KEY (owner_id)
        REFERENCES elder_profiles (user_id) ON DELETE RESTRICT,
    ADD CONSTRAINT requests_volunteer_profile_fk FOREIGN KEY (volunteer_id)
        REFERENCES volunteer_profiles (user_id) ON DELETE RESTRICT;
