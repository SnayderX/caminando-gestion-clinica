-- El codigo de archivo pasa a ser el del sistema anterior siempre que se
-- pueda (decision del usuario del 2026-12-15): la etiqueta del folder ya lo
-- lleva y asi no hay que reetiquetar. Reglas:
--
-- 1. La LL es letra propia, como la CH (V46): «Llanos» -> LL.
-- 2. Cada paciente toma el primer codigo anterior de su sede de registro
--    («Q-15 (America) / ...»), si su letra es la de su apellido.
-- 3. Si dos pacientes tenian el mismo codigo anterior en la sede, lo conserva
--    el mas antiguo; los demas reciben uno nuevo. `codigo_archivo_anterior`
--    no se toca: todos lo siguen viendo.
-- 4. El resto (sin codigo anterior, con otra letra, o con formas que el
--    sistema no genera como «12-345») recibe el siguiente numero libre de su
--    letra y sede, en orden de registro. Los nuevos siguen desde el maximo.
--
-- Deja sin efecto la numeracion de V21/V46/V47 para estos pacientes.

update paciente
set letra_archivo = 'LL'
where letra_archivo = 'L'
  and upper(btrim(apellidos)) like 'LL%';

-- A negativos primero: el indice unico (sede, letra, numero) se comprueba
-- fila a fila y los numeros nuevos se cruzan con los actuales.
update paciente
set numero_archivo = -numero_archivo
where letra_archivo is not null;

with partes as (
    select p.id,
           p.sede_registro_id,
           p.letra_archivo,
           p.created_at,
           x.orden,
           upper(substring(x.parte from '^\s*([^-\s]+)\s*-')) as letra,
           substring(x.parte from '^\s*[^-\s]+\s*-\s*([0-9]{1,9})\s*\(')::int as numero,
           btrim(substring(x.parte from '\(([^)]*)\)\s*$')) as sede
    from paciente p
    cross join lateral unnest(string_to_array(p.codigo_archivo_anterior, ' / '))
        with ordinality as x(parte, orden)
    where p.codigo_archivo_anterior is not null
      and p.letra_archivo is not null
),
primero_de_su_sede as (
    select distinct on (pa.id) pa.*
    from partes pa
    join sede s on s.id = pa.sede_registro_id
    where pa.sede = s.nombre
    order by pa.id, pa.orden
),
ganadores as (
    select distinct on (sede_registro_id, letra, numero) id, numero
    from primero_de_su_sede
    where letra = letra_archivo
      and numero > 0
    order by sede_registro_id, letra, numero, created_at, id
)
update paciente p
set numero_archivo = g.numero
from ganadores g
where p.id = g.id;

with maximos as (
    select sede_registro_id, letra_archivo, max(numero_archivo) as maximo
    from paciente
    where numero_archivo > 0
    group by sede_registro_id, letra_archivo
),
resto as (
    select p.id,
           coalesce(m.maximo, 0)
               + row_number() over (partition by p.sede_registro_id, p.letra_archivo
                                    order by p.created_at, p.id) as numero
    from paciente p
    left join maximos m
           on m.sede_registro_id = p.sede_registro_id
          and m.letra_archivo = p.letra_archivo
    where p.numero_archivo < 0
)
update paciente p
set numero_archivo = r.numero
from resto r
where p.id = r.id;
