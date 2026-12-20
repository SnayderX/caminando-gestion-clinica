-- Sedes iniciales aprobadas (ADR-003, RB-02): América, Kids y Larco.
--
-- Precisa ADR-057: esa decision sigue vigente en cuanto a no sembrar usuarios
-- reales, pero el catalogo de sedes quedo cerrado y en Fase 1 no existe pantalla
-- de administracion de sedes (ADR-059), de modo que el unico aprovisionamiento
-- posible es esta migracion (ADR-070).
--
-- Es idempotente: si la sede ya existe, no se toca, para no reiniciar su
-- correlativo de pacientes.

insert into sede (nombre, codigo, correlativo_paciente, created_at, updated_at) values
    ('América', 'AM', 0, now(), now()),
    ('Kids',    'KI', 0, now(), now()),
    ('Larco',   'LA', 0, now(), now())
on conflict (codigo) do nothing;
