-- Productos cobrados junto con la atencion de la cita (pedido de la clinica
-- del 2026-12-16): Recepcion los suma al cobro y el paciente paga un solo
-- total. Siguen siendo una venta (con su pago de tipo VENTA, su stock y su
-- lugar en los reportes de productos), pero queda unida a la cita: anular
-- el cobro de la cita la anula tambien. Nulo en las ventas de siempre, y en
-- las que se hacen aparte desde una cita ya cobrada.
alter table venta
    add column cita_id bigint,
    add constraint fk_venta_cita foreign key (cita_id) references cita (id);

create index ix_venta_cita on venta (cita_id) where cita_id is not null;
