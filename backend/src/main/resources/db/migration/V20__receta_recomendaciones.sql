-- Recomendaciones en la receta (reunion con el cliente del 2026-09-04).
--
-- El cliente pidio que el PDF de la receta lleve, ademas del diagnostico y
-- la edad del paciente (que salen de la atencion y de la ficha, sin columna
-- nueva), un campo de recomendaciones distinto de las indicaciones: las
-- indicaciones dicen como tomar los medicamentos; las recomendaciones son
-- cuidados generales. Texto libre, opcional e inmutable como el resto de la
-- receta (RB-33).

alter table receta
    add column recomendaciones text;
