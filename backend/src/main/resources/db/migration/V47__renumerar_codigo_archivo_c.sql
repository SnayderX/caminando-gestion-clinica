-- La C queda sin huecos (decision del usuario del 2026-12-15). V46 paso a CH
-- a los apellidos «Ch» y dejo libres sus numeros de C (en Kids no habia C-1).
-- Ahora la C se renumera por sede de registro, en el mismo orden que tenia:
-- C-1, C-2... seguidos. Los folders de C cambian de etiqueta.
--
-- En dos pasos, porque el indice unico por (sede, letra, numero) se comprueba
-- fila a fila: primero a negativos (no chocan con nadie), despues al final.
update paciente
set numero_archivo = -numero_archivo
where letra_archivo = 'C';

with renumerados as (
    select id,
           row_number() over (partition by sede_registro_id order by -numero_archivo, id) as numero
    from paciente
    where letra_archivo = 'C'
)
update paciente p
set numero_archivo = r.numero
from renumerados r
where p.id = r.id;
