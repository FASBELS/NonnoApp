CREATE TABLE private_files (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    kind TEXT NOT NULL CHECK (kind IN ('PROFILE_PHOTO', 'VOICE_NOTE')),
    storage_key TEXT NOT NULL UNIQUE CHECK (
        length(storage_key) BETWEEN 1 AND 512 AND
        storage_key !~ '(^/|(^|/)\.\.(/|$))'
    ),
    media_type TEXT NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0),
    checksum_sha256 TEXT NOT NULL CHECK (checksum_sha256 ~ '^[0-9a-f]{64}$'),
    status TEXT NOT NULL DEFAULT 'READY' CHECK (status IN ('READY', 'DELETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ,
    CONSTRAINT private_files_kind_size_check CHECK (
        (kind = 'PROFILE_PHOTO' AND
         media_type IN ('image/jpeg', 'image/png', 'image/webp') AND
         size_bytes <= 5242880)
        OR
        (kind = 'VOICE_NOTE' AND
         media_type IN ('audio/mpeg', 'audio/mp4', 'audio/ogg', 'audio/webm', 'audio/3gpp') AND
         size_bytes <= 20971520)
    ),
    CONSTRAINT private_files_deleted_check CHECK (
        (status = 'READY' AND deleted_at IS NULL) OR
        (status = 'DELETED' AND deleted_at >= created_at)
    ),
    CONSTRAINT private_files_owner_kind_unique UNIQUE (id, owner_id, kind)
);
CREATE INDEX private_files_owner_created_idx ON private_files (owner_id, created_at DESC);

CREATE TABLE profile_photos (
    user_id UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    file_id UUID NOT NULL UNIQUE,
    file_kind TEXT NOT NULL DEFAULT 'PROFILE_PHOTO' CHECK (file_kind = 'PROFILE_PHOTO'),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT profile_photos_owned_file_fk FOREIGN KEY (file_id, user_id, file_kind)
        REFERENCES private_files (id, owner_id, kind) ON DELETE RESTRICT
);

ALTER TABLE requests ADD CONSTRAINT requests_id_owner_unique UNIQUE (id, owner_id);

CREATE TABLE request_voice_notes (
    request_id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    file_id UUID NOT NULL UNIQUE,
    file_kind TEXT NOT NULL DEFAULT 'VOICE_NOTE' CHECK (file_kind = 'VOICE_NOTE'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT request_voice_notes_request_owner_fk FOREIGN KEY (request_id, owner_id)
        REFERENCES requests (id, owner_id) ON DELETE CASCADE,
    CONSTRAINT request_voice_notes_owned_file_fk FOREIGN KEY (file_id, owner_id, file_kind)
        REFERENCES private_files (id, owner_id, kind) ON DELETE RESTRICT
);

ALTER TABLE requests DROP CONSTRAINT requests_description_check;
ALTER TABLE requests ADD CONSTRAINT requests_description_check CHECK (
    length(description) <= 2000 AND description = btrim(description)
);
