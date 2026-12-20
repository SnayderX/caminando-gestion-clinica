-- Recetas (Fase 2, modulo 4; RF-16, CU-14; ADR-097 sustituye a ADR-042).
--
-- Una receta se emite desde la atencion: lineas de medicamento (texto libre
-- por campo, sin vademecum) e indicaciones generales. El sistema genera el
-- PDF con membrete y lo guarda como documento clinico de la nueva categoria
-- RECETA (la columna documento_clinico.tipo es texto sin restriccion: no hay
-- nada que alterar). Aqui quedan los datos estructurados para mostrarlos sin
-- abrir el PDF y para reemitir corrigiendo.
--
-- Una receta emitida es inmutable (RB-33): ni se edita ni se elimina; para
-- corregirla se emite otra. Por eso una atencion puede tener varias.

create table receta (
    id                   bigint      generated always as identity primary key,
    atencion_id          bigint      not null,
    especialista_id      bigint      not null,
    emitida_por_id       bigint      not null,
    documento_clinico_id bigint      not null,
    indicaciones         text,
    emitida_en           timestamptz not null,
    created_at           timestamptz not null,
    updated_at           timestamptz not null,
    constraint uq_receta_documento     unique (documento_clinico_id),
    constraint fk_receta_atencion      foreign key (atencion_id)          references atencion (id),
    constraint fk_receta_especialista  foreign key (especialista_id)      references especialista (id),
    constraint fk_receta_emitida_por   foreign key (emitida_por_id)       references usuario (id),
    constraint fk_receta_documento     foreign key (documento_clinico_id) references documento_clinico (id)
);

create index ix_receta_atencion on receta (atencion_id);

create table receta_linea (
    receta_id   bigint       not null,
    orden       integer      not null,
    medicamento varchar(200) not null,
    dosis       varchar(200),
    frecuencia  varchar(200),
    duracion    varchar(200),
    primary key (receta_id, orden),
    constraint fk_receta_linea_receta foreign key (receta_id) references receta (id)
);
