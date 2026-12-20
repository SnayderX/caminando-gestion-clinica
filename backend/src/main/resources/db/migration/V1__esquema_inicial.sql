-- Esquema inicial del nucleo de Caminando.
-- Entidades: Sede, Usuario, Rol, Permiso, Especialidad, Especialista y Paciente.
-- Cardinalidades segun ADR-025, ADR-039 y ADR-040.

create table sede (
    id                   bigint      generated always as identity primary key,
    nombre               text        not null,
    codigo               text        not null,
    correlativo_paciente bigint      not null default 0,
    created_at           timestamptz not null,
    updated_at           timestamptz not null,
    constraint uq_sede_codigo unique (codigo)
);

create table usuario (
    id                   bigint      generated always as identity primary key,
    identificador_acceso text        not null,
    contrasena_hash      text        not null,
    activo               boolean     not null,
    created_at           timestamptz not null,
    updated_at           timestamptz not null,
    constraint uq_usuario_identificador_acceso unique (identificador_acceso)
);

create table rol (
    id         bigint      generated always as identity primary key,
    nombre     text        not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_rol_nombre unique (nombre)
);

create table permiso (
    id         bigint      generated always as identity primary key,
    codigo     text        not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_permiso_codigo unique (codigo)
);

create table especialidad (
    id         bigint      generated always as identity primary key,
    nombre     text        not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_especialidad_nombre unique (nombre)
);

-- El vinculo con Usuario es opcional (ADR-039). La restriccion unique impide
-- que dos especialistas compartan la misma cuenta de acceso.
create table especialista (
    id         bigint      generated always as identity primary key,
    usuario_id bigint,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_especialista_usuario unique (usuario_id),
    constraint fk_especialista_usuario foreign key (usuario_id) references usuario (id)
);

-- sede_registro_id es la sede donde el paciente fue registrado y no cambia
-- por sus citas posteriores (ADR-025, RB-23).
create table paciente (
    id               bigint      generated always as identity primary key,
    codigo           text        not null,
    sede_registro_id bigint      not null,
    nombres          text,
    apellidos        text,
    dni              text,
    domicilio        text,
    telefono         text,
    celular          text,
    email            text,
    fecha_nacimiento date,
    created_at       timestamptz not null,
    updated_at       timestamptz not null,
    constraint uq_paciente_codigo unique (codigo),
    constraint fk_paciente_sede_registro foreign key (sede_registro_id) references sede (id)
);

create index ix_paciente_sede_registro on paciente (sede_registro_id);

-- Usuario N:M Rol
create table usuario_rol (
    usuario_id bigint not null,
    rol_id     bigint not null,
    primary key (usuario_id, rol_id),
    constraint fk_usuario_rol_usuario foreign key (usuario_id) references usuario (id),
    constraint fk_usuario_rol_rol foreign key (rol_id) references rol (id)
);

create index ix_usuario_rol_rol on usuario_rol (rol_id);

-- Usuario N:M Sede (RB-04)
create table usuario_sede (
    usuario_id bigint not null,
    sede_id    bigint not null,
    primary key (usuario_id, sede_id),
    constraint fk_usuario_sede_usuario foreign key (usuario_id) references usuario (id),
    constraint fk_usuario_sede_sede foreign key (sede_id) references sede (id)
);

create index ix_usuario_sede_sede on usuario_sede (sede_id);

-- Rol N:M Permiso
create table rol_permiso (
    rol_id     bigint not null,
    permiso_id bigint not null,
    primary key (rol_id, permiso_id),
    constraint fk_rol_permiso_rol foreign key (rol_id) references rol (id),
    constraint fk_rol_permiso_permiso foreign key (permiso_id) references permiso (id)
);

create index ix_rol_permiso_permiso on rol_permiso (permiso_id);

-- Especialista N:M Sede (RB-05)
create table especialista_sede (
    especialista_id bigint not null,
    sede_id         bigint not null,
    primary key (especialista_id, sede_id),
    constraint fk_especialista_sede_especialista foreign key (especialista_id) references especialista (id),
    constraint fk_especialista_sede_sede foreign key (sede_id) references sede (id)
);

create index ix_especialista_sede_sede on especialista_sede (sede_id);

-- Especialista N:M Especialidad (ADR-040)
create table especialista_especialidad (
    especialista_id bigint not null,
    especialidad_id bigint not null,
    primary key (especialista_id, especialidad_id),
    constraint fk_especialista_especialidad_especialista foreign key (especialista_id) references especialista (id),
    constraint fk_especialista_especialidad_especialidad foreign key (especialidad_id) references especialidad (id)
);

create index ix_especialista_especialidad_especialidad on especialista_especialidad (especialidad_id);
