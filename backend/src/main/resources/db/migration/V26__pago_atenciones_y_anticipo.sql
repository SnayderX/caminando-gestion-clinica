-- Pago de atenciones con descuento y anticipo de Biomecanica (RF-17 completo;
-- decisiones del equipo del 2026-09-13, puntos 1 a 6; ADR-114).
--
-- pago gana:
--   tipo: que se cobra. VENTA (lo unico que existia, ADR-105), ATENCION (el
--     importe congelado de la atencion de una cita, ADR-103) o ANTICIPO (una
--     cita con procedimiento previsto de Biomecanica se cobra entera al
--     agendarla, antes de atenderla).
--   importe_original, descuento y motivo_descuento: el descuento es opcional,
--     sin limite, y exige motivo; el monto sigue siendo lo cobrado de verdad
--     (importe_original - descuento), asi que la caja y los reportes leen
--     monto como hasta ahora y ven el descuento aparte.
--   Las filas existentes son ventas sin descuento: tipo VENTA e importe
--     original igual al monto.
--
-- cita gana pago_id: el pago de la atencion y el anticipo viven en la cita
-- (la atencion es 1:1 con ella y el anticipo existe antes de que haya
-- atencion). Al reprogramar, la cita conserva su pago. Apunta al ultimo pago
-- de la cita, vigente o anulado: si se anula, la cita sigue apuntandolo (asi
-- se sabe que quedo anulada y no sin cobrar) y un nuevo cobro lo reemplaza;
-- los pagos anulados anteriores se conservan con su concepto "Cita N". Sigue
-- siendo el que cobra quien apunta al pago, no al reves (V19).

alter table pago
    add column tipo             varchar(20),
    add column importe_original numeric(10, 2),
    add column descuento        numeric(10, 2) not null default 0,
    add column motivo_descuento text;

update pago set tipo = 'VENTA', importe_original = monto;

alter table pago
    alter column tipo set not null,
    alter column importe_original set not null;

alter table pago
    add constraint ck_pago_tipo check (tipo in ('VENTA', 'ATENCION', 'ANTICIPO')),
    add constraint ck_pago_descuento check (descuento >= 0 and monto = importe_original - descuento),
    add constraint ck_pago_motivo_descuento check (descuento = 0 or motivo_descuento is not null);

create index ix_pago_tipo_fecha on pago (tipo, registrado_en desc);

alter table cita add column pago_id bigint;
alter table cita
    add constraint fk_cita_pago foreign key (pago_id) references pago (id),
    add constraint uq_cita_pago unique (pago_id);
