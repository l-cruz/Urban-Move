-- V1__create_reservations_table.sql
-- Migración inicial: tabla principal de reservas

CREATE TABLE IF NOT EXISTS reservations (
    id            UUID        PRIMARY KEY,
    user_id       UUID        NOT NULL,
    vehicle_id    UUID        NOT NULL,
    zone_id       VARCHAR(50) NOT NULL,
    status        VARCHAR(20) NOT NULL CHECK (status IN ('PENDING','CONFIRMED','CANCELLED','EXPIRED')),
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    confirmed_at  TIMESTAMP WITH TIME ZONE,
    cancelled_at  TIMESTAMP WITH TIME ZONE,
    expired_at    TIMESTAMP WITH TIME ZONE
);

-- Índices para consultas frecuentes
CREATE INDEX idx_reservations_user_id   ON reservations (user_id);
CREATE INDEX idx_reservations_vehicle_id ON reservations (vehicle_id);
CREATE INDEX idx_reservations_status    ON reservations (status);
CREATE INDEX idx_reservations_created_at ON reservations (created_at);

