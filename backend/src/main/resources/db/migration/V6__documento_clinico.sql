-- Documentos clinicos asociados a la historia clinica (RF-14, RF-15, RB-19,
-- ADR-044).
--
-- La fotografia no es una tabla aparte: se distingue por el tipo (ADR-034), que
-- guarda la categoria clinica del documento y no el formato del archivo.
--
-- El contenido no vive aqui: la tabla guarda solo la referencia opaca que
-- devuelve la abstraccion de almacenamiento (ADR-023), de modo que cambiar de
-- implementacion no toque el esquema.

create table documento_clinico (
    id                        bigint      generated always as identity primary key,
    historia_clinica_id       bigint      not null,
    tipo                      text        not null,
    nombre_archivo            text        not null,
    tipo_contenido            text        not null,
    tamano_bytes              bigint      not null,
    referencia_almacenamiento text        not null,
    created_at                timestamptz not null,
    updated_at                timestamptz not null,
    constraint uq_documento_clinico_referencia unique (referencia_almacenamiento),
    constraint fk_documento_clinico_historia
        foreign key (historia_clinica_id) references historia_clinica (id)
);

create index ix_documento_clinico_historia on documento_clinico (historia_clinica_id);
