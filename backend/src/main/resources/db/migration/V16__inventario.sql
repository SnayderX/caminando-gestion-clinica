-- Inventario de insumos (Fase 2, modulo 5; RF-26, CU-20; RB-28 a RB-31;
-- ADR-097). Cantidades enteras: un insumo liquido se controla por envase.
--
-- producto: catalogo que gestiona el Administrador. Un producto es insumo
-- (lo consume la atencion), de venta (lo compra el paciente, modulo 6) o
-- ambos; el precio de venta en soles es unico para todas las sedes (RB-31)
-- y solo tiene sentido si se vende. Se desactiva, no se elimina.
--
-- existencia: cantidad y stock minimo por producto y sede (RB-29, RB-30).
-- La cantidad puede quedar en negativo: un consumo sin stock suficiente se
-- registra igual y el producto aparece en Avisos hasta regularizarlo.
--
-- movimiento_inventario: todo cambio de existencias, con signo, resultado,
-- quien, cuando y motivo. Un traslado son dos movimientos (salida en una
-- sede, entrada en otra) que se apuntan mutuamente por sede_contraparte.
-- VENTA queda definido para el modulo 6.
--
-- procedimiento_insumo: lo que cada procedimiento consume (RB-28);
-- atencion_insumo: lo que cada atencion consumio de verdad, ya ajustado.

create table producto (
    id           bigint         generated always as identity primary key,
    nombre       varchar(120)   not null,
    unidad       varchar(30)    not null,
    uso          varchar(10)    not null,
    precio_venta numeric(10, 2),
    activo       boolean        not null default true,
    created_at   timestamptz    not null,
    updated_at   timestamptz    not null,
    constraint uq_producto_nombre unique (nombre),
    constraint ck_producto_uso    check (uso in ('INSUMO', 'VENTA', 'AMBOS')),
    constraint ck_producto_precio check (precio_venta is null or precio_venta >= 0)
);

create table existencia (
    id            bigint      generated always as identity primary key,
    producto_id   bigint      not null,
    sede_id       bigint      not null,
    cantidad      integer     not null default 0,
    stock_minimo  integer     not null default 0,
    created_at    timestamptz not null,
    updated_at    timestamptz not null,
    constraint uq_existencia_producto_sede unique (producto_id, sede_id),
    constraint fk_existencia_producto foreign key (producto_id) references producto (id),
    constraint fk_existencia_sede     foreign key (sede_id)     references sede (id),
    constraint ck_existencia_minimo   check (stock_minimo >= 0)
);

create index ix_existencia_sede on existencia (sede_id);

create table movimiento_inventario (
    id                  bigint      generated always as identity primary key,
    producto_id         bigint      not null,
    sede_id             bigint      not null,
    tipo                varchar(20) not null,
    cantidad            integer     not null,
    cantidad_resultante integer     not null,
    motivo              text,
    registrado_por_id   bigint      not null,
    registrado_en       timestamptz not null,
    atencion_id         bigint,
    sede_contraparte_id bigint,
    created_at          timestamptz not null,
    updated_at          timestamptz not null,
    constraint fk_movimiento_producto        foreign key (producto_id)         references producto (id),
    constraint fk_movimiento_sede            foreign key (sede_id)             references sede (id),
    constraint fk_movimiento_registrado_por  foreign key (registrado_por_id)   references usuario (id),
    constraint fk_movimiento_atencion        foreign key (atencion_id)         references atencion (id),
    constraint fk_movimiento_sede_contraparte foreign key (sede_contraparte_id) references sede (id),
    constraint ck_movimiento_tipo check (tipo in (
        'ENTRADA', 'SALIDA', 'TRASLADO_SALIDA', 'TRASLADO_ENTRADA', 'CONSUMO_ATENCION', 'VENTA', 'AJUSTE')),
    constraint ck_movimiento_cantidad check (cantidad <> 0)
);

create index ix_movimiento_sede_producto_fecha
    on movimiento_inventario (sede_id, producto_id, registrado_en desc);
create index ix_movimiento_atencion on movimiento_inventario (atencion_id);

create table procedimiento_insumo (
    procedimiento_id bigint  not null,
    producto_id      bigint  not null,
    cantidad         integer not null,
    primary key (procedimiento_id, producto_id),
    constraint fk_procedimiento_insumo_procedimiento foreign key (procedimiento_id) references procedimiento (id),
    constraint fk_procedimiento_insumo_producto      foreign key (producto_id)      references producto (id),
    constraint ck_procedimiento_insumo_cantidad check (cantidad > 0)
);

create table atencion_insumo (
    atencion_id bigint  not null,
    producto_id bigint  not null,
    cantidad    integer not null,
    primary key (atencion_id, producto_id),
    constraint fk_atencion_insumo_atencion foreign key (atencion_id) references atencion (id),
    constraint fk_atencion_insumo_producto foreign key (producto_id) references producto (id),
    constraint ck_atencion_insumo_cantidad check (cantidad > 0)
);
