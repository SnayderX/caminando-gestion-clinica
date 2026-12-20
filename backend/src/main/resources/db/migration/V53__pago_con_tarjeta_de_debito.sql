-- Tarjeta de debito como metodo de pago (pedido de la clinica, 2026-12-16).
-- Se registra como los demas: cobrado fuera, anotado en Caminando.
alter table pago drop constraint ck_pago_metodo;
alter table pago add constraint ck_pago_metodo
    check (metodo in ('YAPE', 'PLIN', 'TRANSFERENCIA', 'TARJETA_CREDITO', 'TARJETA_DEBITO', 'EFECTIVO'));

alter table pago_parte drop constraint ck_pago_parte_metodo;
alter table pago_parte add constraint ck_pago_parte_metodo
    check (metodo in ('YAPE', 'PLIN', 'TRANSFERENCIA', 'TARJETA_CREDITO', 'TARJETA_DEBITO', 'EFECTIVO'));
