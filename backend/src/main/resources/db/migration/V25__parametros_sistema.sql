-- Parametros del sistema (RF-13; decision 13 del equipo del 2026-09-13, ADR-112).
--
-- El umbral de inasistencias recurrentes (RB-13) deja de ser una constante
-- provisional en ServicioAvisos y pasa a ser un dato que el Administrador
-- cambia en pantalla. Se guarda como pares clave/valor de texto, con quien y
-- cuando lo cambio por ultima vez, para que otros parametros futuros entren
-- sin migracion nueva. El tipo de cada valor lo conoce el servicio que lo lee.
--
-- Se siembran los dos valores vigentes hasta hoy (3 inasistencias en 6
-- meses): las pruebas de integracion arrancan ya con ellos.

create table parametro (
    clave              text        primary key,
    valor              text        not null,
    actualizado_por_id bigint,
    actualizado_en     timestamptz,
    created_at         timestamptz not null,
    updated_at         timestamptz not null,
    constraint fk_parametro_actualizado_por foreign key (actualizado_por_id) references usuario (id)
);

insert into parametro (clave, valor, created_at, updated_at) values
    ('inasistencias.umbral', '3', now(), now()),
    ('inasistencias.meses',  '6', now(), now())
on conflict (clave) do nothing;
