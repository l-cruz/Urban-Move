-- Catálogo de zonas de operación (metadatos geográficos simplificados: centro + radio).
CREATE TABLE IF NOT EXISTS zones (
    id              VARCHAR(50)      PRIMARY KEY,
    name            VARCHAR(100)     NOT NULL,
    district        VARCHAR(100),
    latitude        DOUBLE PRECISION NOT NULL,
    longitude       DOUBLE PRECISION NOT NULL,
    radius_meters   INTEGER          NOT NULL CHECK (radius_meters > 0),
    parking_allowed BOOLEAN          NOT NULL DEFAULT TRUE,
    max_capacity    INTEGER          NOT NULL DEFAULT 20 CHECK (max_capacity >= 0),
    restrictions    VARCHAR(500),
    active          BOOLEAN          NOT NULL DEFAULT TRUE
);
