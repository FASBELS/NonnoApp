ALTER TABLE requests
    ALTER COLUMN payload_hash TYPE TEXT,
    ALTER COLUMN category TYPE TEXT,
    ALTER COLUMN status TYPE TEXT;

ALTER TABLE requests
    ADD CONSTRAINT requests_payload_hash_check CHECK (payload_hash ~ '^[0-9a-f]{64}$'),
    ADD CONSTRAINT requests_category_check CHECK (
        length(category) BETWEEN 1 AND 40 AND category = btrim(category)
    ),
    ADD CONSTRAINT requests_description_check CHECK (
        length(description) BETWEEN 1 AND 2000 AND description = btrim(description)
    );
