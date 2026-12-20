-- Gestion de sedes en pantalla (RF-02, CU-03; ADR-111). Deroga la parte de
-- ADR-059 que la diferia: el equipo lo decidio el 2026-09-13 al cerrar los
-- pendientes con el cliente.
--
-- direccion y telefono son opcionales: salen en el membrete de recetas,
--   cierres de caja y reportes cuando existen.
-- activa: una sede inactiva no recibe citas nuevas ni pacientes nuevos, pero
--   conserva todo lo que ya tiene y sigue apareciendo en listados y en la
--   Agenda para consultarlo. No hay eliminacion de sedes, como no la hay de
--   usuarios ni de especialistas: el codigo de la sede forma el codigo de
--   paciente (RB-14) y su historial no se puede perder.
-- Las tres sedes sembradas por V3 nacen activas.

alter table sede add column direccion text;
alter table sede add column telefono  text;
alter table sede add column activa    boolean not null default true;
