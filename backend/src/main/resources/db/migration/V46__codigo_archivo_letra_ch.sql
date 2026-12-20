-- La CH es letra propia del codigo de archivo (pedido de la clinica del
-- 2026-12-14; en el sistema anterior ya existia). Desde ahora, un apellido
-- que empieza por «Ch» recibe CH-1, CH-2... por sede (GeneradorCodigoArchivo).
--
-- Los pacientes que ya la tenian con C se recodifican, por decision del
-- usuario: pasan a CH con un correlativo por sede de registro, en el mismo
-- orden que tenian en la C. Su numero de C queda libre (la C sigue desde su
-- maximo, sin reutilizarlo). El codigo anterior del sistema viejo no cambia.
with recodificados as (
    select id,
           row_number() over (partition by sede_registro_id order by numero_archivo, id) as numero
    from paciente
    where letra_archivo = 'C'
      and upper(btrim(apellidos)) like 'CH%'
)
update paciente p
set letra_archivo  = 'CH',
    numero_archivo = r.numero
from recodificados r
where p.id = r.id;
