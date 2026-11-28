ALTER TABLE emergency_challenges ADD COLUMN rejected_at TIMESTAMPTZ;
ALTER TABLE emergency_challenges ADD COLUMN notified_at TIMESTAMPTZ;
ALTER TABLE emergency_challenges ADD COLUMN push_attempts INTEGER NOT NULL DEFAULT 0;
ALTER TABLE emergency_challenges ADD COLUMN push_after TIMESTAMPTZ NOT NULL DEFAULT now();
-- Invalidate legacy SMS challenges: their codes cannot be displayed in the app.
UPDATE emergency_challenges SET rejected_at=now() WHERE used_at IS NULL;
CREATE INDEX emergency_contact_push_idx ON emergency_challenges(push_after) WHERE notified_at IS NULL AND rejected_at IS NULL AND used_at IS NULL;
