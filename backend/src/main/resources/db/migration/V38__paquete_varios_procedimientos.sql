-- Paquetes con varios procedimientos (decision del 2026-12-10): cada uno
-- trae sus sesiones, p. ej. 4 de Laser y 2 de Curacion. Cada atencion
-- descuenta del procedimiento que de verdad se hizo. `sesiones` del paquete
-- queda como el total, la suma de las de sus procedimientos.

create table paquete_procedimiento (
    paquete_id        bigint  not null,
    orden             integer not null,
    procedimiento_id  bigint  not null,
    sesiones          integer not null,
    primary key (paquete_id, orden),
    constraint fk_paquete_procedimiento_paquete       foreign key (paquete_id)       references paquete (id),
    constraint fk_paquete_procedimiento_procedimiento foreign key (procedimiento_id) references procedimiento (id),
    constraint uq_paquete_procedimiento unique (paquete_id, procedimiento_id),
    constraint ck_paquete_procedimiento_sesiones check (sesiones > 0)
);

create table paquete_paciente_procedimiento (
    paquete_paciente_id  bigint  not null,
    orden                integer not null,
    procedimiento_id     bigint  not null,
    sesiones             integer not null,
    primary key (paquete_paciente_id, orden),
    constraint fk_paquete_paciente_procedimiento_paquete       foreign key (paquete_paciente_id) references paquete_paciente (id),
    constraint fk_paquete_paciente_procedimiento_procedimiento foreign key (procedimiento_id)    references procedimiento (id),
    constraint uq_paquete_paciente_procedimiento unique (paquete_paciente_id, procedimiento_id),
    constraint ck_paquete_paciente_procedimiento_sesiones check (sesiones > 0)
);

create index ix_paquete_paciente_procedimiento_procedimiento
    on paquete_paciente_procedimiento (procedimiento_id);

insert into paquete_procedimiento (paquete_id, orden, procedimiento_id, sesiones)
select id, 0, procedimiento_id, sesiones from paquete;

insert into paquete_paciente_procedimiento (paquete_paciente_id, orden, procedimiento_id, sesiones)
select id, 0, procedimiento_id, sesiones from paquete_paciente;

alter table paquete drop column procedimiento_id;
alter table paquete_paciente drop column procedimiento_id;
