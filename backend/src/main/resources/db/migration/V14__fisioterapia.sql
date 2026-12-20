-- Fisioterapia (Fase 2, modulo 3; RF-25, CU-19; ADR-097 cierra RB-22).
--
-- Evaluacion fisioterapeutica inicial: una por historia, como la podologica
-- (ADR-098). La abre el especialista de Fisioterapia y se edita sobre la
-- misma ficha; "sesiones previstas" se propone al abrir un plan.
--
-- Plan de tratamiento: objetivo, sesiones previstas, fecha de inicio y
-- estado (Activo, Completado, Abandonado). Un paciente puede tener varios a
-- lo largo del tiempo, pero solo uno Activo a la vez: lo garantiza el indice
-- unico parcial, no solo el servicio.
--
-- Sesion: cada atencion de fisioterapia se vincula al plan activo como
-- sesion N con su evolucion. El dolor no se repite aqui: es el
-- atencion.dolor_inicio que ya existe desde ADR-099. Una sesion nunca se
-- borra ni cambia de plan; por eso la numeracion no tiene huecos.

create table evaluacion_fisioterapeutica (
    id                  bigint      generated always as identity primary key,
    historia_clinica_id bigint      not null,
    especialista_id     bigint      not null,
    fecha               date        not null,
    motivo              text,
    zona_afectada       text,
    inicio_evolucion    text,
    dolor               integer,
    rango_movimiento    text,
    fuerza_muscular     text,
    pruebas_funcionales text,
    objetivo            text,
    sesiones_previstas  integer,
    created_at          timestamptz not null,
    updated_at          timestamptz not null,
    constraint uq_evaluacion_fisioterapeutica_historia unique (historia_clinica_id),
    constraint fk_evaluacion_fisioterapeutica_historia     foreign key (historia_clinica_id) references historia_clinica (id),
    constraint fk_evaluacion_fisioterapeutica_especialista foreign key (especialista_id)     references especialista (id),
    constraint ck_evaluacion_fisioterapeutica_dolor    check (dolor is null or dolor between 0 and 10),
    constraint ck_evaluacion_fisioterapeutica_sesiones check (sesiones_previstas is null or sesiones_previstas > 0)
);

create table plan_tratamiento (
    id                  bigint      generated always as identity primary key,
    historia_clinica_id bigint      not null,
    especialista_id     bigint      not null,
    objetivo            text,
    sesiones_previstas  integer     not null,
    fecha_inicio        date        not null,
    estado              varchar(20) not null,
    motivo_cierre       text,
    cerrado_en          timestamptz,
    cerrado_por_id      bigint,
    created_at          timestamptz not null,
    updated_at          timestamptz not null,
    constraint fk_plan_tratamiento_historia     foreign key (historia_clinica_id) references historia_clinica (id),
    constraint fk_plan_tratamiento_especialista foreign key (especialista_id)     references especialista (id),
    constraint fk_plan_tratamiento_cerrado_por  foreign key (cerrado_por_id)      references usuario (id),
    constraint ck_plan_tratamiento_sesiones check (sesiones_previstas > 0),
    constraint ck_plan_tratamiento_estado   check (estado in ('ACTIVO', 'COMPLETADO', 'ABANDONADO'))
);

create index ix_plan_tratamiento_historia on plan_tratamiento (historia_clinica_id);

-- Un solo plan activo por historia.
create unique index uq_plan_tratamiento_activo
    on plan_tratamiento (historia_clinica_id)
    where estado = 'ACTIVO';

create table sesion_tratamiento (
    id                  bigint      generated always as identity primary key,
    plan_tratamiento_id bigint      not null,
    atencion_id         bigint      not null,
    numero              integer     not null,
    evolucion           text,
    created_at          timestamptz not null,
    updated_at          timestamptz not null,
    constraint uq_sesion_tratamiento_atencion    unique (atencion_id),
    constraint uq_sesion_tratamiento_plan_numero unique (plan_tratamiento_id, numero),
    constraint fk_sesion_tratamiento_plan     foreign key (plan_tratamiento_id) references plan_tratamiento (id),
    constraint fk_sesion_tratamiento_atencion foreign key (atencion_id)         references atencion (id),
    constraint ck_sesion_tratamiento_numero check (numero > 0)
);
