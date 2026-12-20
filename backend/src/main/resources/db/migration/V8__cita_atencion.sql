-- Cita y Atencion (RF-07 a RF-10; RB-07, RB-09 a RB-11, RB-24, RB-25;
-- ADR-030, ADR-031, ADR-036, ADR-037).
--
-- EstadoCita se persiste como texto (ADR-030): DISPONIBLE, PENDIENTE,
-- ATENDIDO, CANCELADO, NO_ASISTIO. La inasistencia se maneja dentro de Cita
-- mediante el propio estado y una observacion opcional (ADR-031, RB-11), sin
-- entidad propia.
--
-- paciente_id es nulo mientras la cita esta en estado DISPONIBLE: representa
-- una franja abierta que Recepcion crea para un especialista y sede, sin
-- paciente asignado todavia, y que despues convierte en PENDIENTE al
-- asignarle un paciente.
--
-- fecha_hora_fin se calcula a partir de fecha_hora_inicio y duracion_minutos:
-- la duracion no es fija, Recepcion la introduce manualmente (RB-24).

create table cita (
    id                        bigint      generated always as identity primary key,
    sede_id                   bigint      not null,
    especialista_id           bigint      not null,
    paciente_id               bigint,
    fecha_hora_inicio         timestamptz not null,
    fecha_hora_fin            timestamptz not null,
    duracion_minutos          integer     not null,
    estado                    text        not null,
    observacion_inasistencia  text,
    created_at                timestamptz not null,
    updated_at                timestamptz not null,
    constraint fk_cita_sede foreign key (sede_id) references sede (id),
    constraint fk_cita_especialista foreign key (especialista_id) references especialista (id),
    constraint fk_cita_paciente foreign key (paciente_id) references paciente (id),
    constraint ck_cita_duracion_positiva check (duracion_minutos > 0)
);

create index ix_cita_sede on cita (sede_id);
create index ix_cita_especialista on cita (especialista_id, fecha_hora_inicio);
create index ix_cita_paciente on cita (paciente_id);

-- Cita 1:1 Atencion (ADR-037). El contenido de la atencion en esta fase es
-- solo una observacion en texto libre: Procedimiento y Receta quedan
-- diferidos (ADR-042 y pendiente de catalogo de Procedimiento).
create table atencion (
    id          bigint      generated always as identity primary key,
    cita_id     bigint      not null,
    observacion text,
    created_at  timestamptz not null,
    updated_at  timestamptz not null,
    constraint uq_atencion_cita unique (cita_id),
    constraint fk_atencion_cita foreign key (cita_id) references cita (id)
);
