-- Reunion con el cliente del 2026-09-04 (cambia RB-27): un procedimiento puede
-- pertenecer a varias especialidades con un solo precio. Laser, ozono, alta
-- frecuencia, oxigeno y curaciones los hacen tanto podologos como tecnicas en
-- enfermeria; hasta hoy habia que duplicar el procedimiento por especialidad.
--
-- Ademas, dos especialidades nuevas del catalogo (ADR-060): «Tecnica en
-- enfermeria», que recibe citas propias con su columna en la agenda, y
-- «Biomecanica».

insert into especialidad (nombre, created_at, updated_at)
values ('Técnica en enfermería', now(), now()),
       ('Biomecánica', now(), now())
on conflict (nombre) do nothing;

-- 1. La relacion N:M, cargada con la especialidad que cada procedimiento tenia.
create table procedimiento_especialidad (
    procedimiento_id bigint not null,
    especialidad_id  bigint not null,
    primary key (procedimiento_id, especialidad_id),
    constraint fk_procedimiento_especialidad_procedimiento
        foreign key (procedimiento_id) references procedimiento (id),
    constraint fk_procedimiento_especialidad_especialidad
        foreign key (especialidad_id) references especialidad (id)
);

insert into procedimiento_especialidad (procedimiento_id, especialidad_id)
select id, especialidad_id from procedimiento;

create index ix_procedimiento_especialidad_especialidad
    on procedimiento_especialidad (especialidad_id);

-- 2. El nombre pasa a ser unico en todo el catalogo: el mismo procedimiento es
--    una sola fila con varias especialidades. Si dos filas compartian nombre en
--    especialidades distintas (antes era valido), la mas nueva se renombra con
--    su especialidad entre parentesis; el Administrador las funde a mano.
with repetidos as (
    select p.id,
           p.nombre,
           e.nombre as especialidad,
           row_number() over (partition by p.nombre order by p.id) as orden
    from procedimiento p
    join especialidad e on e.id = p.especialidad_id
)
update procedimiento p
set nombre = r.nombre || ' (' || r.especialidad || ')'
from repetidos r
where r.id = p.id
  and r.orden > 1;

alter table procedimiento
    drop constraint uq_procedimiento_nombre_especialidad,
    drop constraint fk_procedimiento_especialidad,
    drop column especialidad_id,
    add constraint uq_procedimiento_nombre unique (nombre);
