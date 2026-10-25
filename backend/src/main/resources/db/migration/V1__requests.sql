CREATE TABLE requests (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    payload_hash CHAR(64) NOT NULL,
    category VARCHAR(40) NOT NULL,
    description TEXT NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDIENTE',
    volunteer_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT requests_operation_unique UNIQUE (owner_id, operation_id),
    CONSTRAINT requests_status_check CHECK (status IN ('PENDIENTE', 'ACEPTADA', 'FINALIZADA', 'CANCELADA')),
    CONSTRAINT requests_assignment_check CHECK (
        (status = 'PENDIENTE' AND volunteer_id IS NULL)
        OR (status IN ('ACEPTADA', 'FINALIZADA') AND volunteer_id IS NOT NULL)
        OR status = 'CANCELADA'
    ),
    CONSTRAINT requests_latitude_check CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT requests_longitude_check CHECK (longitude BETWEEN -180 AND 180)
);

CREATE INDEX requests_owner_created_idx ON requests (owner_id, created_at DESC);
CREATE INDEX requests_pending_idx ON requests (created_at DESC) WHERE status = 'PENDIENTE';
