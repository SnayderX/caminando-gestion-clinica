-- Reunion con el cliente del 2026-09-04: tres datos nuevos del paciente.
--
-- 1. Codigo de archivo fisico (etiqueta del folder): primera letra de
--    `apellidos` en mayuscula, sin tilde y con la Ñ como letra propia, mas un
--    correlativo por letra y por sede de registro (Q-1, Q-2... en America;
--    Q-1, Q-2... en Kids). Se guarda en dos columnas para poder calcular el
--    siguiente correlativo con un max(); el codigo se compone al leer. No
--    cambia nunca, aunque se corrija el apellido. Un paciente sin apellidos
--    queda sin codigo hasta que lo tenga (decision del 2026-09-04).
-- 2. Especialista preferido, opcional y solo informativo.
-- 3. Marca de paciente problematico con motivo; solo Administracion la pone
--    y la quita, todos la ven.

alter table paciente
    add column letra_archivo             text,
    add column numero_archivo            integer,
    add column especialista_preferido_id bigint,
    add column problematico              boolean not null default false,
    add column motivo_problematico       text,
    add constraint fk_paciente_especialista_preferido
        foreign key (especialista_preferido_id) references especialista (id),
    add constraint ck_paciente_archivo_completo
        check ((letra_archivo is null) = (numero_archivo is null));

create unique index uq_paciente_codigo_archivo
    on paciente (sede_registro_id, letra_archivo, numero_archivo)
    where letra_archivo is not null;

create index ix_paciente_especialista_preferido
    on paciente (especialista_preferido_id);

-- Los pacientes existentes reciben su codigo en orden de registro
-- (created_at, y el id como desempate), por letra y por sede.
with letras as (
    select id,
           sede_registro_id,
           created_at,
           upper(translate(left(btrim(apellidos), 1),
                           'áéíóúàèìòùäëïöüâêîôûÁÉÍÓÚÀÈÌÒÙÄËÏÖÜÂÊÎÔÛ',
                           'aeiouaeiouaeiouaeiouAEIOUAEIOUAEIOUAEIOU')) as letra
    from paciente
    where apellidos is not null
      and btrim(apellidos) <> ''
),
numerados as (
    select id,
           letra,
           row_number() over (partition by sede_registro_id, letra order by created_at, id) as numero
    from letras
)
update paciente p
set letra_archivo  = n.letra,
    numero_archivo = n.numero
from numerados n
where n.id = p.id;
