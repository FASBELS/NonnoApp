CREATE TABLE email_verifications (
    email text PRIMARY KEY,
    code_hash text NOT NULL,
    sent_at timestamptz NOT NULL DEFAULT now(),
    attempts integer NOT NULL DEFAULT 0
);

ALTER TABLE users ADD COLUMN email_verified_at timestamptz;
ALTER TABLE notification_jobs DROP CONSTRAINT notification_jobs_kind_check;
ALTER TABLE notification_jobs ADD CONSTRAINT notification_jobs_kind_check CHECK
(kind IN ('NEARBY_REQUEST','REQUEST_ACCEPTED','REQUEST_CANCELLED','REQUEST_FINISHED',
          'REQUEST_EXPIRED','REQUEST_CREATED','REMINDER','VOLUNTEER_CANCELLED'));

DROP INDEX requests_pending_expiry_idx;
CREATE INDEX requests_pending_expiry_idx ON requests(updated_at) WHERE status='PENDIENTE';
