-- Precio cambiado al cobrar la cita (pedido de la clinica del 2026-12-15):
-- Recepcion puede cobrar mas o menos que el importe, sin motivo. Se guarda
-- igual que un descuento: importe_original es el de la lista y descuento la
-- diferencia, negativa si se cobro de mas. El monto nunca es negativo. El
-- motivo deja de ser obligatorio en la base; el descuento con motivo de
-- ventas y cuotas (ADR-114) lo sigue exigiendo el servicio.
alter table pago drop constraint ck_pago_descuento;
alter table pago add constraint ck_pago_descuento
    check (monto >= 0 and monto = importe_original - descuento);
alter table pago drop constraint ck_pago_motivo_descuento;
