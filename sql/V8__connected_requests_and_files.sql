-- Additive integration: V1-V7 and all existing rows remain intact.
ALTER TABLE requests ADD COLUMN reference TEXT NOT NULL DEFAULT '' CHECK (length(reference) <= 500);
ALTER TABLE requests ADD COLUMN location_consent BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE private_files ADD COLUMN operation_id TEXT;
ALTER TABLE private_files ADD COLUMN extension TEXT;
CREATE UNIQUE INDEX private_files_owner_operation_idx ON private_files(owner_id, operation_id)
    WHERE operation_id IS NOT NULL;
ALTER TABLE notification_jobs DROP CONSTRAINT notification_jobs_kind_check;
ALTER TABLE notification_jobs ADD CONSTRAINT notification_jobs_kind_check CHECK
    (kind IN ('NEARBY_REQUEST', 'REQUEST_ACCEPTED', 'REQUEST_CANCELLED', 'REQUEST_FINISHED', 'REMINDER'));
