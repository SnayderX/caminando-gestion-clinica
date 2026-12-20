-- El paciente pidio a este especialista (pedido de la clinica del 2026-12-12):
-- el sistema anterior lo marcaba en cada cita ("solicito podologo") y la
-- agenda lo muestra con unos piecitos. Solo tiene sentido con especialista.
alter table cita add column especialista_solicitado boolean not null default false;
alter table cita add constraint ck_cita_solicitado_con_especialista check (
    not especialista_solicitado or especialista_id is not null);
