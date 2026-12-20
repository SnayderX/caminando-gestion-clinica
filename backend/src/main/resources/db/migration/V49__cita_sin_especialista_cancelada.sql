-- Una cita «sin asignar» (V39) tambien puede cancelarse o quedar como No
-- asistio sin que nadie la tome. La regla anterior solo admitia Pendiente y
-- Recepcion no podia cancelarlas (error de la base, 2026-12-15).
alter table cita drop constraint ck_cita_sin_especialista;
alter table cita add constraint ck_cita_sin_especialista check (
    especialista_id is not null
    or (paciente_id is not null and estado in ('PENDIENTE', 'CANCELADO', 'NO_ASISTIO')));

-- Y una cita puede volver a «sin asignar» al cambiar de especialista desde la
-- agenda (pedido de la clinica del 2026-12-15): su historial lo registra.
alter table cita_cambio alter column especialista_nuevo_id drop not null;
