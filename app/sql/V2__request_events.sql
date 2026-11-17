CREATE TABLE request_events (
    sequence BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id UUID NOT NULL UNIQUE,
    request_id UUID NOT NULL REFERENCES requests(id) ON DELETE CASCADE,
    status TEXT NOT NULL CHECK (status IN ('PENDIENTE', 'ACEPTADA', 'FINALIZADA', 'CANCELADA')),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX request_events_request_sequence_idx ON request_events (request_id, sequence);
CREATE INDEX requests_volunteer_updated_idx ON requests (volunteer_id, updated_at DESC)
    WHERE volunteer_id IS NOT NULL;
