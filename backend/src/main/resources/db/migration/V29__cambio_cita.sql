-- Historial de cambios de una cita (reunion con el cliente del 2026-10-08,
-- punto 6; ADR-124).
--
-- cita_cambio: una fila por cada vez que una cita se mueve -- reprogramar
--   desde el formulario, arrastrar en la rejilla o correr un bloque. Guarda
--   especialista, inicio y duracion de antes y de despues, quien y cuando, y
--   el motivo, obligatorio. Es inmutable: no se edita ni se borra.

create table cita_cambio (
    id                       bigint      generated always as identity primary key,
    cita_id                  bigint      not null,
    especialista_anterior_id bigint      not null,
    especialista_nuevo_id    bigint      not null,
    inicio_anterior          timestamptz not null,
    inicio_nuevo             timestamptz not null,
    duracion_anterior        integer     not null,
    duracion_nueva           integer     not null,
    motivo                   text        not null,
    realizado_por_id         bigint      not null,
    realizado_en             timestamptz not null,
    created_at               timestamptz not null,
    updated_at               timestamptz not null,
    constraint fk_cita_cambio_cita                 foreign key (cita_id)                  references cita (id),
    constraint fk_cita_cambio_especialista_anterior foreign key (especialista_anterior_id) references especialista (id),
    constraint fk_cita_cambio_especialista_nuevo    foreign key (especialista_nuevo_id)    references especialista (id),
    constraint fk_cita_cambio_realizado_por        foreign key (realizado_por_id)         references usuario (id),
    constraint ck_cita_cambio_motivo check (length(trim(motivo)) > 0)
);
create index ix_cita_cambio_cita on cita_cambio (cita_id, realizado_en desc);
