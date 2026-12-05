ALTER TABLE emergency_alerts
    ADD COLUMN latitude DOUBLE PRECISION CHECK (latitude BETWEEN -90 AND 90),
    ADD COLUMN longitude DOUBLE PRECISION CHECK (longitude BETWEEN -180 AND 180),
    ADD CONSTRAINT emergency_alert_location_pair_check
        CHECK ((latitude IS NULL) = (longitude IS NULL));

ALTER TABLE emergency_alert_recipients
    ADD COLUMN confirmed_at TIMESTAMPTZ;

CREATE INDEX emergency_alert_unconfirmed_idx
    ON emergency_alert_recipients(alert_id, volunteer_id)
    WHERE confirmed_at IS NULL;
