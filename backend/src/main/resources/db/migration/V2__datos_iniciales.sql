-- Roles iniciales del sistema (ADR-049, ADR-056).
-- No se siembran usuarios ni sedes (ADR-057): el primer Administrador se crea
-- mediante el bootstrap por variables de entorno (ADR-058) y las sedes las
-- configura el equipo.

insert into rol (nombre, created_at, updated_at) values
    ('ADMINISTRADOR', now(), now()),
    ('RECEPCION',     now(), now()),
    ('ESPECIALISTA',  now(), now()),
    ('CAJA',          now(), now());
