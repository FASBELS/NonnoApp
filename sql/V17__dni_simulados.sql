CREATE TABLE dni_simulados (
    dni varchar(8) PRIMARY KEY CHECK (dni ~ '^0000000[0-9]$'),
    nombre varchar(120) NOT NULL,
    policiales boolean NOT NULL,
    penales boolean NOT NULL,
    judiciales boolean NOT NULL
);

-- Solo identidades ficticias para la demostración de registro.
INSERT INTO dni_simulados (dni, nombre, policiales, penales, judiciales) VALUES
    ('00000001', 'Carlos Ramírez Torres', false, false, false),
    ('00000002', 'Lucía Mendoza Flores', false, false, false),
    ('00000003', 'Andrés Vega Ruiz', false, true, false),
    ('00000004', 'Mariana López Díaz', true, false, false),
    ('00000005', 'Diego Ramos Pérez', false, true, true);
