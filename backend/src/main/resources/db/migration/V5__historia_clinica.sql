-- Historia clinica del paciente (RF-11, ADR-038).
--
-- La relacion es 1:1 con Paciente: la clave foranea es unica y no nula. La
-- entidad no lleva contenido clinico propio; este cuelga de los documentos
-- clinicos (RB-19) y, mas adelante, de las atenciones.
--
-- El podologo de la ultima cita no se persiste aqui: se deriva de Cita/Atencion
-- (RB-18, ADR-033).

create table historia_clinica (
    id          bigint      generated always as identity primary key,
    paciente_id bigint      not null,
    created_at  timestamptz not null,
    updated_at  timestamptz not null,
    constraint uq_historia_clinica_paciente unique (paciente_id),
    constraint fk_historia_clinica_paciente foreign key (paciente_id) references paciente (id)
);

-- Los pacientes registrados antes de esta migracion tambien deben tener su
-- historia: el alta la crea desde ahora, pero el 1:1 obligatorio rige para
-- todos. Es idempotente.
insert into historia_clinica (paciente_id, created_at, updated_at)
select p.id, now(), now()
from paciente p
where not exists (
    select 1 from historia_clinica h where h.paciente_id = p.id
);
