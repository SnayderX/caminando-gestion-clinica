-- Paquetes de procedimientos en cuotas y recordatorios del paciente (reunion
-- con el cliente del 2026-10-08, punto 2; reglas cerradas por el equipo el
-- 2026-10-09; ADR-125).
--
-- paquete: catalogo del Administrador. Un procedimiento, cuantas sesiones,
--   precio total en soles y en cuantas cuotas se paga. Se desactiva, no se
--   elimina.
-- paquete_paciente: un paquete asignado a un paciente, vendido en una sede
--   (la que cobra sus cuotas). Congela nombre, procedimiento, sesiones y
--   precio del catalogo: cambiar el catalogo no lo toca. Activo, Completado
--   (gasto sus sesiones) o Abandonado (con motivo; las cuotas pendientes se
--   siguen debiendo).
-- cuota_paquete: las cuotas iguales del paquete (el redondeo, en la ultima),
--   con su vencimiento editable al asignar. Apunta a su ultimo pago, vigente o
--   anulado, como la cita (ADR-114).
-- atencion_procedimiento.paquete_paciente_id: el procedimiento realizado que
--   consumio una sesion de un paquete; no suma al importe de la cita. Las
--   sesiones usadas se cuentan de aqui, no se guardan.
-- recordatorio_paciente: notas con fecha desde la ficha; desde su fecha salen
--   en los Avisos hasta que alguien las marca hechas.
-- pago.tipo admite CUOTA.
-- parametro cuotas.dias_aviso: con cuantos dias de antelacion una cuota esta
--   "por vencer". Arranca en 3.

create table paquete (
    id                bigint         generated always as identity primary key,
    nombre            varchar(120)   not null,
    procedimiento_id  bigint         not null,
    sesiones          integer        not null,
    precio            numeric(10, 2) not null,
    numero_cuotas     integer        not null,
    activo            boolean        not null default true,
    created_at        timestamptz    not null,
    updated_at        timestamptz    not null,
    constraint uq_paquete_nombre unique (nombre),
    constraint fk_paquete_procedimiento foreign key (procedimiento_id) references procedimiento (id),
    constraint ck_paquete_sesiones check (sesiones > 0),
    constraint ck_paquete_precio   check (precio > 0),
    constraint ck_paquete_cuotas   check (numero_cuotas > 0)
);

create table paquete_paciente (
    id                 bigint         generated always as identity primary key,
    paciente_id        bigint         not null,
    paquete_id         bigint         not null,
    sede_id            bigint         not null,
    nombre             varchar(120)   not null,
    procedimiento_id   bigint         not null,
    sesiones           integer        not null,
    precio             numeric(10, 2) not null,
    estado             varchar(20)    not null,
    motivo_abandono    text,
    asignado_por_id    bigint         not null,
    asignado_en        timestamptz    not null,
    abandonado_por_id  bigint,
    abandonado_en      timestamptz,
    created_at         timestamptz    not null,
    updated_at         timestamptz    not null,
    constraint fk_paquete_paciente_paciente       foreign key (paciente_id)       references paciente (id),
    constraint fk_paquete_paciente_paquete        foreign key (paquete_id)        references paquete (id),
    constraint fk_paquete_paciente_sede           foreign key (sede_id)           references sede (id),
    constraint fk_paquete_paciente_procedimiento  foreign key (procedimiento_id)  references procedimiento (id),
    constraint fk_paquete_paciente_asignado_por   foreign key (asignado_por_id)   references usuario (id),
    constraint fk_paquete_paciente_abandonado_por foreign key (abandonado_por_id) references usuario (id),
    constraint ck_paquete_paciente_estado check (estado in ('ACTIVO', 'COMPLETADO', 'ABANDONADO')),
    constraint ck_paquete_paciente_abandono check (
        (estado = 'ABANDONADO') = (motivo_abandono is not null and abandonado_por_id is not null))
);
create index ix_paquete_paciente_paciente on paquete_paciente (paciente_id, asignado_en);
create index ix_paquete_paciente_sede on paquete_paciente (sede_id);

create table cuota_paquete (
    id                  bigint         generated always as identity primary key,
    paquete_paciente_id bigint         not null,
    numero              integer        not null,
    importe             numeric(10, 2) not null,
    vence_el            date           not null,
    pago_id             bigint,
    created_at          timestamptz    not null,
    updated_at          timestamptz    not null,
    constraint uq_cuota_paquete_numero unique (paquete_paciente_id, numero),
    constraint uq_cuota_paquete_pago   unique (pago_id),
    constraint fk_cuota_paquete_paquete foreign key (paquete_paciente_id) references paquete_paciente (id),
    constraint fk_cuota_paquete_pago    foreign key (pago_id)             references pago (id),
    constraint ck_cuota_paquete_numero  check (numero > 0),
    constraint ck_cuota_paquete_importe check (importe > 0)
);
create index ix_cuota_paquete_vence on cuota_paquete (vence_el);

alter table atencion_procedimiento
    add column paquete_paciente_id bigint,
    add constraint fk_atencion_procedimiento_paquete
        foreign key (paquete_paciente_id) references paquete_paciente (id);
create index ix_atencion_procedimiento_paquete on atencion_procedimiento (paquete_paciente_id);

create table recordatorio_paciente (
    id             bigint      generated always as identity primary key,
    paciente_id    bigint      not null,
    fecha          date        not null,
    texto          text        not null,
    creado_por_id  bigint      not null,
    creado_en      timestamptz not null,
    hecho_por_id   bigint,
    hecho_en       timestamptz,
    created_at     timestamptz not null,
    updated_at     timestamptz not null,
    constraint fk_recordatorio_paciente_paciente  foreign key (paciente_id)   references paciente (id),
    constraint fk_recordatorio_paciente_creado_por foreign key (creado_por_id) references usuario (id),
    constraint fk_recordatorio_paciente_hecho_por  foreign key (hecho_por_id)  references usuario (id),
    constraint ck_recordatorio_paciente_texto check (length(trim(texto)) > 0),
    constraint ck_recordatorio_paciente_hecho check ((hecho_por_id is null) = (hecho_en is null))
);
create index ix_recordatorio_paciente_pendientes on recordatorio_paciente (fecha) where hecho_en is null;
create index ix_recordatorio_paciente_paciente on recordatorio_paciente (paciente_id, fecha desc);

alter table pago drop constraint ck_pago_tipo;
alter table pago add constraint ck_pago_tipo check (tipo in ('VENTA', 'ATENCION', 'ANTICIPO', 'CUOTA'));

insert into parametro (clave, valor, created_at, updated_at) values
    ('cuotas.dias_aviso', '3', now(), now())
on conflict (clave) do nothing;
