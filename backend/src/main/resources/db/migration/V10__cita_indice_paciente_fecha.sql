-- Sostiene tanto la subconsulta correlacionada del orden por ultima cita
-- como el MAX(fecha_hora_inicio) agrupado usado para la columna en el
-- orden por defecto (RB-18, ADR-092 paso 6).
create index ix_cita_paciente_fecha_hora_inicio on cita (paciente_id, fecha_hora_inicio);

-- Queda cubierto por el prefijo izquierdo del compuesto anterior.
drop index ix_cita_paciente;
