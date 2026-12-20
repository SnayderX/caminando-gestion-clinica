-- Registro de acciones relevantes (RF-22, ADR-027).
--
-- Entidad autonoma: no tiene claves foraneas hacia los recursos auditados, de
-- modo que el registro sobreviva a su eliminacion (ADR-035). El recurso se
-- identifica por su tipo y su identificador, sin integridad referencial.
--
-- El usuario se guarda por su identificador de acceso y no por su id, para que
-- el registro siga siendo legible aunque la cuenta cambie o desaparezca.

create table registro_auditoria (
    id                   bigint      generated always as identity primary key,
    ocurrido_en          timestamptz not null,
    identificador_acceso text        not null,
    accion               text        not null,
    tipo_recurso         text        not null,
    id_recurso           bigint,
    detalle              text
);

create index ix_registro_auditoria_ocurrido_en on registro_auditoria (ocurrido_en desc);
create index ix_registro_auditoria_recurso on registro_auditoria (tipo_recurso, id_recurso);
