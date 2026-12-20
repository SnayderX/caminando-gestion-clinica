-- Peso y estatura actuales del paciente, en el bloque de antecedentes de su
-- historia clinica (decision del 2026-11-05, ADR-126). Un solo valor de cada
-- uno, que se reemplaza al actualizar; no hay historial por atencion.
--
-- Peso en kilos con un decimal y estatura en metros con dos, como los
-- escribia el sistema anterior. Opcionales: una historia sin medir queda en
-- nulo. Los limites son los mismos que valida la API.

alter table historia_clinica
    add column peso     numeric(4, 1),
    add column estatura numeric(3, 2),
    add constraint ck_historia_clinica_peso check (peso between 2 and 250),
    add constraint ck_historia_clinica_estatura check (estatura between 0.40 and 2.30);
