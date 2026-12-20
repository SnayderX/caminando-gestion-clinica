-- Historia clinica con campos propios (Fase 2, modulo 1; RF-24, CU-18;
-- ADR-097 sustituye a ADR-075).
--
-- Antecedentes: listas fijas mas texto libre por bloque. Las listas son
-- catalogo sembrado aqui, no gestionado en pantalla: cambiarlas es una
-- decision clinica y va por migracion. El "otra" de alergias es una columna
-- de texto en la historia, no una fila del catalogo.
--
-- Evaluacion inicial podologica: una por historia, la abre el Especialista
-- en la primera consulta. Los valores cerrados (tipo de pie, riesgo, pulsos,
-- sensibilidad, alteraciones) son enumeraciones del codigo, guardadas como
-- texto; no hace falta tabla de catalogo porque no se editan.

-- Catalogos de antecedentes ------------------------------------------------

create table condicion_clinica (
    id     bigint       generated always as identity primary key,
    codigo varchar(40)  not null,
    nombre varchar(120) not null,
    orden  integer      not null,
    constraint uq_condicion_clinica_codigo unique (codigo)
);

insert into condicion_clinica (codigo, nombre, orden)
values ('DIABETES',               'Diabetes',                                     1),
       ('HIPERTENSION',           'Hipertensión',                                 2),
       ('ANTICOAGULANTES',        'Anticoagulantes o antiagregantes',             3),
       ('INSUFICIENCIA_VASCULAR', 'Insuficiencia vascular periférica',            4),
       ('NEUROPATIA',             'Neuropatía periférica',                        5),
       ('ARTRITIS_ARTROSIS',      'Artritis o artrosis',                          6),
       ('INMUNOSUPRESION',        'Inmunosupresión',                              7),
       ('EMBARAZO',               'Embarazo',                                     8),
       ('MARCAPASOS',             'Marcapasos (contraindica electroterapia)',     9);

create table tipo_alergia (
    id     bigint       generated always as identity primary key,
    codigo varchar(40)  not null,
    nombre varchar(120) not null,
    orden  integer      not null,
    constraint uq_tipo_alergia_codigo unique (codigo)
);

insert into tipo_alergia (codigo, nombre, orden)
values ('LATEX',               'Látex',                     1),
       ('YODO',                'Yodo o povidona',           2),
       ('ANTIBIOTICOS',        'Antibióticos (penicilina)', 3),
       ('ANESTESICOS_LOCALES', 'Anestésicos locales',       4),
       ('ADHESIVOS',           'Adhesivos o esparadrapo',   5);

-- Antecedentes en la historia ----------------------------------------------

alter table historia_clinica
    add column alergia_otra                    text,
    add column medicacion_actual               text,
    add column antecedentes_otros              text,
    add column observaciones                   text,
    add column antecedentes_modificado_en      timestamptz,
    add column antecedentes_modificado_por_id  bigint,
    add constraint fk_historia_clinica_antecedentes_modificado_por
        foreign key (antecedentes_modificado_por_id) references usuario (id);

create table historia_clinica_condicion (
    historia_clinica_id  bigint not null,
    condicion_clinica_id bigint not null,
    primary key (historia_clinica_id, condicion_clinica_id),
    constraint fk_hc_condicion_historia   foreign key (historia_clinica_id)  references historia_clinica (id),
    constraint fk_hc_condicion_condicion  foreign key (condicion_clinica_id) references condicion_clinica (id)
);

create table historia_clinica_alergia (
    historia_clinica_id bigint not null,
    tipo_alergia_id     bigint not null,
    primary key (historia_clinica_id, tipo_alergia_id),
    constraint fk_hc_alergia_historia foreign key (historia_clinica_id) references historia_clinica (id),
    constraint fk_hc_alergia_tipo     foreign key (tipo_alergia_id)     references tipo_alergia (id)
);

-- Evaluacion inicial podologica --------------------------------------------

create table evaluacion_podologica (
    id                          bigint      generated always as identity primary key,
    historia_clinica_id         bigint      not null,
    especialista_id             bigint      not null,
    fecha                       date        not null,
    motivo_consulta             text,
    calzado_habitual            text,
    actividad                   text,
    tipo_pie_derecho            varchar(20),
    tipo_pie_izquierdo          varchar(20),
    alteracion_otra_derecho     text,
    alteracion_otra_izquierdo   text,
    riesgo_pie_diabetico        varchar(20) not null,
    pulsos_derecho              varchar(20),
    pulsos_izquierdo            varchar(20),
    sensibilidad_derecho        varchar(20),
    sensibilidad_izquierdo      varchar(20),
    piel_unas                   text,
    marcha                      text,
    diagnostico_inicial         text,
    plan_inicial                text,
    created_at                  timestamptz not null,
    updated_at                  timestamptz not null,
    constraint uq_evaluacion_podologica_historia unique (historia_clinica_id),
    constraint fk_evaluacion_podologica_historia     foreign key (historia_clinica_id) references historia_clinica (id),
    constraint fk_evaluacion_podologica_especialista foreign key (especialista_id)     references especialista (id)
);

create table evaluacion_podologica_alteracion (
    evaluacion_podologica_id bigint      not null,
    pie                      varchar(10) not null,
    alteracion               varchar(30) not null,
    primary key (evaluacion_podologica_id, pie, alteracion),
    constraint fk_evaluacion_alteracion_evaluacion
        foreign key (evaluacion_podologica_id) references evaluacion_podologica (id)
);
