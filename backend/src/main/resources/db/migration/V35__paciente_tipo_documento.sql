-- Carnet de extranjeria (decision del 2026-12-10). El numero sigue en `dni`;
-- el tipo dice que documento es. La unicidad pasa a ser por tipo y numero
-- dentro del grupo (ADR-073, ADR-127): un carnet solo choca con otro carnet.
alter table paciente
    add column tipo_documento varchar(20) not null default 'DNI'
        constraint ck_paciente_tipo_documento check (tipo_documento in ('DNI', 'CARNET_EXTRANJERIA'));

drop index uq_paciente_grupo_dni;
create unique index uq_paciente_grupo_documento
    on paciente (grupo_pacientes_id, tipo_documento, dni) where dni is not null;
