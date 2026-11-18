-- Zonas iniciales (Las Palmas de Gran Canaria). ZONE-7 no permite aparcar: sirve para demostrar la validación
-- al finalizar un viaje.
INSERT INTO zones (id, name, district, latitude, longitude, radius_meters, parking_allowed, max_capacity,
                   restrictions, active) VALUES
    ('ZONE-1', 'Triana',            'Vegueta-Cono Sur-Tafira', 28.1036, -15.4161, 500, TRUE,  20, NULL, TRUE),
    ('ZONE-2', 'Vegueta',           'Vegueta-Cono Sur-Tafira', 28.0999, -15.4140, 450, TRUE,  15, NULL, TRUE),
    ('ZONE-3', 'Santa Catalina',    'Isleta-Puerto-Guanarteme', 28.1408, -15.4310, 500, TRUE,  25, NULL, TRUE),
    ('ZONE-4', 'Las Canteras',      'Isleta-Puerto-Guanarteme', 28.1390, -15.4375, 700, TRUE,  30, NULL, TRUE),
    ('ZONE-5', 'Mesa y López',      'Centro',                  28.1312, -15.4337, 400, TRUE,  20, NULL, TRUE),
    ('ZONE-6', 'Siete Palmas',      'Ciudad Alta',             28.1029, -15.4486, 600, TRUE,  15, NULL, TRUE),
    ('ZONE-7', 'Parque San Telmo',  'Centro',                  28.1080, -15.4166, 200, FALSE, 0,
     'Zona peatonal: no se permite dejar recursos', TRUE)
ON CONFLICT (id) DO NOTHING;
