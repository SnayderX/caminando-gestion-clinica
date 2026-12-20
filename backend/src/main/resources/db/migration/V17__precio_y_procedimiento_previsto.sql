-- Precio unico de producto que se suma a la cita, importes congelados en la
-- atencion y procedimiento previsto en la cita (ADR-103; cambia ADR-099 y
-- ADR-102).
--
-- Todo producto lleva un precio en soles (RB-31), sea insumo o de venta: al
-- consumirse en una atencion se suma al importe de la cita. Deja de existir
-- el "precio de venta solo si se vende".
--
-- La atencion congela el precio de cada procedimiento y de cada insumo en el
-- momento de registrarla, para que el reporte no cambie cuando cambie el
-- catalogo. Las filas anteriores toman el precio vigente del catalogo.
--
-- La cita guarda el procedimiento que el paciente quiere al agendar
-- (opcional); el especialista lo confirma o cambia en la atencion.

alter table producto rename column precio_venta to precio;
update producto set precio = 0 where precio is null;
alter table producto alter column precio set not null;
alter table producto drop constraint ck_producto_precio;
alter table producto add constraint ck_producto_precio check (precio >= 0);

alter table atencion_procedimiento add column precio numeric(10, 2) not null default 0;
update atencion_procedimiento ap
set precio = coalesce(p.precio_referencia, 0)
from procedimiento p
where p.id = ap.procedimiento_id;

alter table atencion_insumo add column precio_unitario numeric(10, 2) not null default 0;
update atencion_insumo ai
set precio_unitario = p.precio
from producto p
where p.id = ai.producto_id;

alter table cita
    add column procedimiento_previsto_id bigint,
    add constraint fk_cita_procedimiento_previsto
        foreign key (procedimiento_previsto_id) references procedimiento (id);
