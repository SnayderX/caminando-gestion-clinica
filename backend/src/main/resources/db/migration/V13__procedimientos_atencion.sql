-- Procedimientos y atencion enriquecida (Fase 2, modulo 2; RF-23, RF-10;
-- CU-17, CU-10; ADR-097).
--
-- El catalogo de procedimientos lo gestiona el Administrador en pantalla:
-- alta, edicion y desactivar (no se elimina: una atencion pasada lo
-- referencia). Cada procedimiento pertenece a una especialidad (RB-27). Los
-- insumos que consume llegan con Inventario (modulo 5), no aqui.
--
-- La atencion deja de ser una sola observacion: procedimientos realizados,
-- diagnostico, indicaciones, dolor al inicio (0-10), proxima cita sugerida
-- en dias, y quien la registro / modifico (RB-32). Las fotos son documentos
-- clinicos que ademas apuntan a la atencion; siguen colgando de la historia
-- (RB-19).

create table procedimiento (
    id                        bigint         generated always as identity primary key,
    nombre                    varchar(120)   not null,
    especialidad_id           bigint         not null,
    duracion_sugerida_minutos integer,
    precio_referencia         numeric(10, 2),
    activo                    boolean        not null default true,
    created_at                timestamptz    not null,
    updated_at                timestamptz    not null,
    constraint uq_procedimiento_nombre_especialidad unique (especialidad_id, nombre),
    constraint fk_procedimiento_especialidad foreign key (especialidad_id) references especialidad (id),
    constraint ck_procedimiento_duracion check (duracion_sugerida_minutos is null or duracion_sugerida_minutos > 0),
    constraint ck_procedimiento_precio   check (precio_referencia is null or precio_referencia >= 0)
);

create index ix_procedimiento_especialidad on procedimiento (especialidad_id);

alter table atencion
    add column diagnostico       text,
    add column indicaciones      text,
    add column dolor_inicio      integer,
    add column proxima_cita_dias integer,
    add column registrada_por_id bigint,
    add column modificada_en     timestamptz,
    add column modificada_por_id bigint,
    add constraint ck_atencion_dolor         check (dolor_inicio is null or dolor_inicio between 0 and 10),
    add constraint ck_atencion_proxima_cita  check (proxima_cita_dias is null or proxima_cita_dias > 0),
    add constraint fk_atencion_registrada_por foreign key (registrada_por_id) references usuario (id),
    add constraint fk_atencion_modificada_por foreign key (modificada_por_id) references usuario (id);

-- Las atenciones anteriores a esta migracion no saben quien las registro
-- (solo la auditoria lo sabe): para ellas, la edicion queda en manos del
-- especialista de la cita.

create table atencion_procedimiento (
    atencion_id      bigint not null,
    procedimiento_id bigint not null,
    primary key (atencion_id, procedimiento_id),
    constraint fk_atencion_procedimiento_atencion      foreign key (atencion_id)      references atencion (id),
    constraint fk_atencion_procedimiento_procedimiento foreign key (procedimiento_id) references procedimiento (id)
);

alter table documento_clinico
    add column atencion_id bigint,
    add constraint fk_documento_clinico_atencion foreign key (atencion_id) references atencion (id);

create index ix_documento_clinico_atencion on documento_clinico (atencion_id);
