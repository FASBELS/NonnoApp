ALTER TABLE notification_devices
    ADD COLUMN session_id UUID REFERENCES auth_sessions(id) ON DELETE SET NULL;
CREATE INDEX notification_devices_session_idx ON notification_devices(session_id);
-- Legacy registrations cannot identify which phone session created them.
-- Opening the app registers the same device token against its active session.
UPDATE notification_devices SET revoked_at=now() WHERE revoked_at IS NULL;
