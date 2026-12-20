-- Pago minimo y venta de productos (Fase 2, modulo 6; RF-17 acotado, RF-27,
-- CU-15, CU-21; RB-26, RB-31; ADR-097). Lo justo de Pagos para cobrar una
-- venta: Caja, cierre y reportes siguen esperando al cliente.
--
-- pago: lo que ya se cobro fuera del sistema (ninguno se procesa online,
--   RB-26). Monto en soles, metodo, quien y cuando lo registro, y un concepto
--   legible. Estado REGISTRADO o ANULADO; anular exige motivo, guarda quien y
--   cuando, y no elimina nada. No apunta a su concepto: es la venta (y en el
--   futuro la atencion) quien apunta al pago, para que este modulo no dependa
--   de los que cobran.
-- venta: sede, paciente opcional (puede comprar alguien sin ficha), total y
--   el pago que la cubre entero. Sus lineas congelan el precio unitario del
--   catalogo en ese momento: cambiar el precio despues no altera ventas
--   pasadas. Se anula anulando su pago, y el stock vuelve.
-- movimiento_inventario gana venta_id, para que el historial diga que venta
--   descontó cada unidad, y el tipo ANULACION_VENTA para devolver el stock.

create table pago (
    id                bigint         generated always as identity primary key,
    sede_id           bigint         not null,
    monto             numeric(10, 2) not null,
    metodo            varchar(20)    not null,
    concepto          varchar(200)   not null,
    estado            varchar(12)    not null,
    registrado_por_id bigint         not null,
    registrado_en     timestamptz    not null,
    anulado_por_id    bigint,
    anulado_en        timestamptz,
    motivo_anulacion  text,
    created_at        timestamptz    not null,
    updated_at        timestamptz    not null,
    constraint fk_pago_sede           foreign key (sede_id)           references sede (id),
    constraint fk_pago_registrado_por foreign key (registrado_por_id) references usuario (id),
    constraint fk_pago_anulado_por    foreign key (anulado_por_id)    references usuario (id),
    constraint ck_pago_monto  check (monto >= 0),
    constraint ck_pago_metodo check (metodo in ('YAPE', 'PLIN', 'TRANSFERENCIA', 'TARJETA_CREDITO', 'EFECTIVO')),
    constraint ck_pago_estado check (estado in ('REGISTRADO', 'ANULADO')),
    constraint ck_pago_anulacion check (
        (estado = 'REGISTRADO' and anulado_por_id is null and anulado_en is null and motivo_anulacion is null)
        or (estado = 'ANULADO' and anulado_por_id is not null and anulado_en is not null and motivo_anulacion is not null))
);
create index ix_pago_sede_fecha on pago (sede_id, registrado_en desc);

create table venta (
    id                bigint         generated always as identity primary key,
    sede_id           bigint         not null,
    paciente_id       bigint,
    pago_id           bigint         not null,
    total             numeric(10, 2) not null,
    registrado_por_id bigint         not null,
    registrado_en     timestamptz    not null,
    created_at        timestamptz    not null,
    updated_at        timestamptz    not null,
    constraint uq_venta_pago            unique (pago_id),
    constraint fk_venta_sede            foreign key (sede_id)           references sede (id),
    constraint fk_venta_paciente        foreign key (paciente_id)       references paciente (id),
    constraint fk_venta_pago            foreign key (pago_id)           references pago (id),
    constraint fk_venta_registrado_por  foreign key (registrado_por_id) references usuario (id),
    constraint ck_venta_total check (total >= 0)
);
create index ix_venta_sede_fecha on venta (sede_id, registrado_en desc);
create index ix_venta_paciente on venta (paciente_id);

create table venta_linea (
    venta_id        bigint         not null,
    producto_id     bigint         not null,
    cantidad        integer        not null,
    precio_unitario numeric(10, 2) not null,
    primary key (venta_id, producto_id),
    constraint fk_venta_linea_venta    foreign key (venta_id)    references venta (id),
    constraint fk_venta_linea_producto foreign key (producto_id) references producto (id),
    constraint ck_venta_linea_cantidad check (cantidad > 0),
    constraint ck_venta_linea_precio   check (precio_unitario >= 0)
);

alter table movimiento_inventario add column venta_id bigint;
alter table movimiento_inventario
    add constraint fk_movimiento_venta foreign key (venta_id) references venta (id);
create index ix_movimiento_venta on movimiento_inventario (venta_id);

alter table movimiento_inventario drop constraint ck_movimiento_tipo;
alter table movimiento_inventario add constraint ck_movimiento_tipo check (tipo in (
    'ENTRADA', 'SALIDA', 'TRASLADO_SALIDA', 'TRASLADO_ENTRADA', 'CONSUMO_ATENCION',
    'VENTA', 'ANULACION_VENTA', 'AJUSTE'));
