CREATE TABLE notification_devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    platform TEXT NOT NULL DEFAULT 'ANDROID' CHECK (platform = 'ANDROID'),
    token_ciphertext BYTEA NOT NULL CHECK (octet_length(token_ciphertext) > 0),
    token_sha256 TEXT NOT NULL UNIQUE CHECK (token_sha256 ~ '^[0-9a-f]{64}$'),
    registered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at TIMESTAMPTZ,
    CONSTRAINT notification_devices_time_check CHECK (
        last_seen_at >= registered_at AND
        (revoked_at IS NULL OR revoked_at >= registered_at)
    )
);
CREATE INDEX notification_devices_user_active_idx ON notification_devices (user_id)
    WHERE revoked_at IS NULL;

CREATE TABLE notification_jobs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    request_id UUID REFERENCES requests (id) ON DELETE RESTRICT,
    event_sequence BIGINT REFERENCES request_events (sequence) ON DELETE SET NULL,
    kind TEXT NOT NULL CHECK (
        kind IN ('NEARBY_REQUEST', 'REQUEST_ACCEPTED', 'REQUEST_CANCELLED', 'REMINDER')
    ),
    status TEXT NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'CANCELLED')),
    dedupe_key TEXT NOT NULL UNIQUE CHECK (
        length(dedupe_key) BETWEEN 1 AND 200 AND dedupe_key = btrim(dedupe_key)
    ),
    available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ,
    CONSTRAINT notification_jobs_sent_check CHECK (
        (status = 'SENT' AND sent_at IS NOT NULL AND sent_at >= created_at) OR
        (status <> 'SENT' AND sent_at IS NULL)
    )
);
CREATE INDEX notification_jobs_ready_idx ON notification_jobs (available_at, id)
    WHERE status = 'PENDING';
CREATE INDEX notification_jobs_recipient_created_idx
    ON notification_jobs (recipient_id, created_at DESC);
CREATE INDEX notification_jobs_request_idx ON notification_jobs (request_id)
    WHERE request_id IS NOT NULL;
CREATE INDEX notification_jobs_event_idx ON notification_jobs (event_sequence)
    WHERE event_sequence IS NOT NULL;

CREATE TABLE notification_attempts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES notification_jobs (id) ON DELETE CASCADE,
    device_id UUID REFERENCES notification_devices (id) ON DELETE SET NULL,
    outcome TEXT NOT NULL CHECK (outcome IN ('SENT', 'RETRY', 'REJECTED')),
    provider_code TEXT CHECK (provider_code IS NULL OR length(provider_code) <= 100),
    attempted_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX notification_attempts_job_idx ON notification_attempts (job_id, attempted_at DESC);
CREATE INDEX notification_attempts_device_idx ON notification_attempts (device_id)
    WHERE device_id IS NOT NULL;
