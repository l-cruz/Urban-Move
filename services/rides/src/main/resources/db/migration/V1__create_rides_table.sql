-- V1__create_rides_table.sql
CREATE TABLE IF NOT EXISTS rides (
    id                  UUID        PRIMARY KEY,
    user_id             UUID        NOT NULL,
    vehicle_id          UUID        NOT NULL,
    origin_zone_id      VARCHAR(50) NOT NULL,
    destination_zone_id VARCHAR(50),
    status              VARCHAR(20) NOT NULL CHECK (status IN ('IN_PROGRESS','FINISHED')),
    started_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    finished_at         TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_rides_user_id    ON rides (user_id);
CREATE INDEX idx_rides_vehicle_id ON rides (vehicle_id);
CREATE INDEX idx_rides_status     ON rides (status);
CREATE INDEX idx_rides_started_at ON rides (started_at);

