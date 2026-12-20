-- Limite de intentos de inicio de sesion (decision del 2026-12-12): 5 fallos
-- seguidos bloquean el acceso 15 minutos. La clave es el identificador escrito,
-- en minusculas, exista o no la cuenta: asi el aviso es el mismo para todos y no
-- revela que usuarios existen.
create table intento_acceso (
    identificador  varchar(150) primary key,
    fallidos       integer      not null default 0,
    ultimo_fallo   timestamptz,
    bloqueado_hasta timestamptz,
    constraint ck_intento_acceso_fallidos check (fallidos >= 0)
);

create index ix_intento_acceso_ultimo_fallo on intento_acceso (ultimo_fallo);
