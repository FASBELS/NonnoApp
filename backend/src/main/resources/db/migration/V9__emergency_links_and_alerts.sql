CREATE TABLE emergency_identities (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    dni_key TEXT NOT NULL UNIQUE
);

CREATE TABLE emergency_links (
    elder_id UUID NOT NULL REFERENCES elder_profiles(user_id) ON DELETE CASCADE,
    volunteer_id UUID NOT NULL REFERENCES volunteer_profiles(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (elder_id, volunteer_id)
);
CREATE INDEX emergency_links_volunteer_idx ON emergency_links(volunteer_id);

CREATE TABLE emergency_primary_contacts (
    elder_id UUID PRIMARY KEY,
    volunteer_id UUID NOT NULL,
    FOREIGN KEY (elder_id, volunteer_id)
        REFERENCES emergency_links(elder_id, volunteer_id) ON DELETE CASCADE
);

CREATE TABLE emergency_challenges (
    id UUID PRIMARY KEY,
    elder_id UUID NOT NULL REFERENCES elder_profiles(user_id) ON DELETE CASCADE,
    volunteer_id UUID NOT NULL REFERENCES volunteer_profiles(user_id) ON DELETE CASCADE,
    code_key TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ,
    used_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 5)
);
CREATE INDEX emergency_challenges_elder_idx ON emergency_challenges(elder_id, created_at DESC);
CREATE INDEX emergency_challenges_volunteer_idx ON emergency_challenges(volunteer_id, created_at DESC);

CREATE TABLE emergency_alerts (
    id UUID PRIMARY KEY,
    elder_id UUID NOT NULL REFERENCES elder_profiles(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX emergency_alerts_elder_idx ON emergency_alerts(elder_id, created_at DESC);

CREATE TABLE emergency_alert_recipients (
    alert_id UUID NOT NULL REFERENCES emergency_alerts(id) ON DELETE CASCADE,
    volunteer_id UUID NOT NULL REFERENCES volunteer_profiles(user_id) ON DELETE CASCADE,
    dispatched_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    PRIMARY KEY (alert_id, volunteer_id)
);
CREATE INDEX emergency_alert_pending_idx ON emergency_alert_recipients(alert_id)
    WHERE dispatched_at IS NULL;
