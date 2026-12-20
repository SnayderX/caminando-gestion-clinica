-- Motivo de la consulta (RF-07), texto libre y opcional. Lo introduce
-- Recepcion al crear la cita, junto al resto de datos de la reserva; no es
-- una regla de negocio numerada, es un dato descriptivo que ya pedia el
-- rediseno visual de Agenda y Nueva cita.

alter table cita add column motivo text;
