-- «En consulta» manual (pedido de la clinica del 2026-12-14): Recepcion o el
-- especialista lo marcan al hacer pasar al paciente. Ya no se deduce de la
-- hora ni de la confirmacion. Nulo: no esta en consulta.
alter table cita add column en_consulta_desde timestamptz;
