-- Codigo de archivo del sistema anterior (decision del 2026-12-12). La
-- migracion recalcula el codigo de archivo con las reglas de Caminando, pero
-- las carpetas fisicas llevan el anterior: se guarda aparte, se muestra en la
-- ficha y el listado, y se busca por el. Lo llena la carga de pacientes del
-- sistema anterior ("M-592 (América)"; varios separados por " / " si la
-- persona tenia mas de una ficha). Nulo en los pacientes de Caminando.
alter table paciente add column codigo_archivo_anterior text;

create index ix_paciente_trgm_codigo_archivo_anterior
    on paciente using gin (lower(codigo_archivo_anterior) gin_trgm_ops);
