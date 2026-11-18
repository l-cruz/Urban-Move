-- Perfiles de usuario (datos personales y preferencias). Sin credenciales: eso es de identity.
CREATE TABLE IF NOT EXISTS profiles (
    user_id                UUID         PRIMARY KEY,
    email                  VARCHAR(160) NOT NULL,
    role                   VARCHAR(20)  NOT NULL DEFAULT 'USER',
    full_name              VARCHAR(120) NOT NULL,
    phone                  VARCHAR(20),
    preferred_vehicle_type VARCHAR(10)  NOT NULL DEFAULT 'ANY' CHECK (preferred_vehicle_type IN ('BIKE', 'SCOOTER',
                                                                                                  'ANY')),
    notifications_enabled  BOOLEAN      NOT NULL DEFAULT TRUE,
    status                 VARCHAR(10)  NOT NULL CHECK (status IN ('ACTIVE', 'DELETED')),
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    deleted_at             TIMESTAMP WITH TIME ZONE
);

-- Idempotencia del consumidor de eventos.
CREATE TABLE IF NOT EXISTS processed_events (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
