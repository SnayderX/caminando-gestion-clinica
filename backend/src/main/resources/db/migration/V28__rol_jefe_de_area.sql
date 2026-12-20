-- Rol Jefe de area (reunion con el cliente del 2026-10-08, ADR-123).
--
-- Tiene los permisos del Administrador limitados a una sola sede: entra en el
-- alcance por sede de usuario_sede como cualquier otro rol (RB-04), sin el
-- acceso global del Administrador (ADR-055). Lo que puede hacer lo decide la
-- matriz fija de Permisos (ADR-117), no la tabla rol_permiso.

insert into rol (nombre, created_at, updated_at) values
    ('JEFE_AREA', now(), now());
