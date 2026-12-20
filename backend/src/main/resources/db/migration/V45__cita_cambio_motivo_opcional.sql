-- El motivo de un cambio de cita deja de ser obligatorio (pedido de la
-- clinica del 2026-12-14): mover una cita o cambiarle el especialista debe
-- ser rapido. Si se escribe, sigue quedando en el historial; si no, queda
-- nulo. ck_cita_cambio_motivo sigue impidiendo un motivo de solo espacios.
alter table cita_cambio alter column motivo drop not null;
