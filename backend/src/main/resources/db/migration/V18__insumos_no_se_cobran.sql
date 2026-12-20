-- Los insumos de un tratamiento no se cobran (ADR-104, que enmienda
-- ADR-103): son costo del procedimiento. Lo que se cobra al paciente son los
-- procedimientos (precio congelado en atencion_procedimiento) y, en el
-- modulo 6, los productos de venta.
--
-- Vuelve el precio de venta opcional, solo para lo que se vende (ADR-102), y
-- desaparece el precio unitario congelado de los insumos consumidos. Los
-- insumos puros pierden el precio que ADR-103 les habia exigido.

alter table atencion_insumo drop column precio_unitario;

alter table producto rename column precio to precio_venta;
alter table producto alter column precio_venta drop not null;
update producto set precio_venta = null where uso = 'INSUMO';
alter table producto drop constraint ck_producto_precio;
alter table producto add constraint ck_producto_precio check (precio_venta is null or precio_venta >= 0);
