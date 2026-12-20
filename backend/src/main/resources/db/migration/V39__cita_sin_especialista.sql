-- Citas sin especialista asignado (decision del 2026-12-10): una curacion la
-- hace cualquier podologo que este libre, y nadie sabe de antemano cual. La
-- cita se agenda "sin asignar" y la toma el especialista que registra la
-- atencion; Recepcion tambien puede asignarla antes. Solo una cita Pendiente
-- con paciente puede estar sin asignar: una franja libre es de alguien, y lo
-- atendido o cancelado ya tiene quien.
alter table cita alter column especialista_id drop not null;
alter table cita add constraint ck_cita_sin_especialista check (
    especialista_id is not null or (estado = 'PENDIENTE' and paciente_id is not null));

-- Asignar una cita sin especialista queda en su historial de cambios.
alter table cita_cambio alter column especialista_anterior_id drop not null;
