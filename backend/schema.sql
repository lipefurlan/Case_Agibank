-- Referência: é isto que o app cria sozinho no primeiro start (init_db).
-- Pode rodar à mão no console do Postgres do Railway se preferir.
CREATE TABLE IF NOT EXISTS reviews (
    id          SERIAL PRIMARY KEY,
    show_id     INTEGER     NOT NULL,
    device_id   VARCHAR(64) NOT NULL,
    rating      INTEGER     NOT NULL CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    text        TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_reviews_show_device UNIQUE (show_id, device_id)
);
CREATE INDEX IF NOT EXISTS ix_reviews_show_id ON reviews (show_id);
