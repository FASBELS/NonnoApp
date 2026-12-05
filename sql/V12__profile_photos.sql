CREATE TABLE account_photo_bytes (
    user_id uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    content bytea NOT NULL CHECK (octet_length(content) BETWEEN 1 AND 1048576),
    updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE notification_jobs DROP CONSTRAINT notification_jobs_kind_check;
ALTER TABLE notification_jobs ADD CONSTRAINT notification_jobs_kind_check CHECK
(kind IN ('NEARBY_REQUEST','REQUEST_ACCEPTED','REQUEST_CANCELLED','REQUEST_FINISHED','REQUEST_EXPIRED','REQUEST_CREATED','REMINDER'));
CREATE INDEX requests_pending_expiry_idx ON requests(created_at) WHERE status='PENDIENTE';
