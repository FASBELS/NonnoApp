CREATE TABLE IF NOT EXISTS private_files (
    id VARCHAR(36) PRIMARY KEY,
    owner_id VARCHAR(128) NOT NULL,
    operation_id VARCHAR(128) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    mime VARCHAR(64) NOT NULL,
    extension VARCHAR(8) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    created_at BIGINT NOT NULL,
    request_id VARCHAR(128),
    CONSTRAINT private_files_owner_operation UNIQUE (owner_id, operation_id)
);
