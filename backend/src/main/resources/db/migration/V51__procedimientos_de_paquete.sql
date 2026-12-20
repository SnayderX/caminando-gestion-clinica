-- Sesiones de paquete como procedimientos (pedido de la clinica del
-- 2026-12-15): Quiropodia y Terapia laser u ozono, de la 1 a la 12, para
-- registrar cada sesion en la atencion. Precio S/ 0 (el paquete ya se cobro),
-- Podologia como sus procedimientos sueltos, activos y sin insumos.
--
-- Solo se crean donde existe el catalogo real de la clinica (lo trae la
-- migracion de datos del sistema anterior): las bases vacias de desarrollo y
-- de pruebas quedan como estaban. Si alguno ya existe, no se repite.
with sesiones as (
    select format('QUIROPODIA #%s DE PAQUETE', n) as nombre from generate_series(1, 12) as n
    union all
    select format('TERAPIA LASER U OZONO # %s PAQUETE', n) from generate_series(1, 12) as n
), nuevos as (
    insert into procedimiento (nombre, duracion_sugerida_minutos, precio_referencia, activo, created_at, updated_at)
    select s.nombre, null, 0, true, now(), now()
    from sesiones s
    where exists (select 1 from procedimiento where nombre = 'QUIROPODIA ADULTO (PROFILAXIS PODOLOGICA)')
      and exists (select 1 from especialidad where nombre = 'Podología')
    on conflict (nombre) do nothing
    returning id
)
insert into procedimiento_especialidad (procedimiento_id, especialidad_id)
select nuevos.id, especialidad.id
from nuevos
cross join especialidad
where especialidad.nombre = 'Podología';
