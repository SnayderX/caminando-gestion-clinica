-- Indices para que la busqueda de pacientes y la agenda no se vuelvan lentas
-- con los anos (revision del 2026-12-08). Medidos sobre una copia con los
-- 33 785 pacientes del sistema anterior y 825 000 citas (seis anos de agenda
-- con sus huecos Disponibles):
--
--   busqueda de pacientes por texto   30,6 ms -> 0,7 ms
--   agenda del dia de una sede          2,8 ms -> 1,1 ms
--
-- 1. Busqueda de pacientes (ADR-069): compara el texto con `like '%...%'` en
--    seis columnas, y un indice B-tree no sirve para un comodin al principio:
--    sin esto se recorre la tabla entera en cada tecla del buscador de Nueva
--    cita, Ventas y Pacientes. Los indices de trigramas si lo resuelven, desde
--    tres caracteres. Son sobre las mismas expresiones que usa la consulta
--    (`lower(...)` en las de texto, la columna tal cual en los telefonos).
--    pg_trgm es una extension de confianza: la crea el dueno de la base.
create extension if not exists pg_trgm;

create index ix_paciente_trgm_codigo on paciente using gin (lower(codigo) gin_trgm_ops);
create index ix_paciente_trgm_dni on paciente using gin (lower(dni) gin_trgm_ops);
create index ix_paciente_trgm_nombres on paciente using gin (lower(nombres) gin_trgm_ops);
create index ix_paciente_trgm_apellidos on paciente using gin (lower(apellidos) gin_trgm_ops);
create index ix_paciente_trgm_telefono on paciente using gin (telefono gin_trgm_ops);
create index ix_paciente_trgm_celular on paciente using gin (celular gin_trgm_ops);

-- 2. Agenda: la consulta del dia pide «de esta sede o de Biomecanica de otra
--    sede de su podologo» (ADR-106) en un rango de fechas. Con el `or` no hay
--    indice de sede que valga, y hasta ahora se resolvia recorriendo el de
--    especialista una vez por especialista: rapido con 20, cada vez peor con
--    mas. Uno por fecha sola acota al dia primero, sea cual sea el filtro.
create index ix_cita_fecha_hora_inicio on cita (fecha_hora_inicio);

-- 3. Resumen del dia, avisos, caja y reportes filtran por sede y rango de
--    fechas. Este indice cubre tambien lo que hacia el de sede sola.
create index ix_cita_sede_fecha_hora_inicio on cita (sede_id, fecha_hora_inicio);
drop index ix_cita_sede;
