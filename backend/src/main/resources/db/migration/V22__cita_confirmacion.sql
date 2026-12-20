-- Confirmacion de citas (reunion con el cliente del 2026-09-04).
--
-- Una cita registrada con mas de 7 dias de anticipacion nace "pendiente de
-- confirmacion"; Recepcion o Administracion llaman al paciente y la marcan
-- confirmada o no confirmada. Es un dato aparte del estado de RB-09: la cita
-- sigue Pendiente y se atiende igual, la confirmacion solo informa. Nulo
-- cuando no aplica (citas a 7 dias o menos, franjas Disponibles, o citas
-- anteriores a esta migracion).
alter table cita
    add column confirmacion text,
    add constraint ck_cita_confirmacion
        check (confirmacion is null
               or confirmacion in ('PENDIENTE_CONFIRMACION', 'CONFIRMADO', 'NO_CONFIRMADO'));
