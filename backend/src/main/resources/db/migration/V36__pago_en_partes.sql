-- Pago dividido entre metodos (decision del 2026-12-10): parte en efectivo y
-- parte por transferencia, por ejemplo. Cada pago tiene una o mas partes, que
-- suman su monto. `pago.metodo` queda nulo cuando hay mas de una.
create table pago_parte (
    id      bigint         generated always as identity primary key,
    pago_id bigint         not null,
    metodo  varchar(20)    not null,
    monto   numeric(10, 2) not null,
    constraint fk_pago_parte_pago foreign key (pago_id) references pago (id),
    constraint ck_pago_parte_monto check (monto >= 0),
    constraint ck_pago_parte_metodo
        check (metodo in ('YAPE', 'PLIN', 'TRANSFERENCIA', 'TARJETA_CREDITO', 'EFECTIVO')),
    constraint uq_pago_parte_metodo unique (pago_id, metodo)
);

create index ix_pago_parte_pago on pago_parte (pago_id);

-- Los pagos que ya existen tienen un solo metodo: una parte por todo el monto.
insert into pago_parte (pago_id, metodo, monto)
select id, metodo, monto from pago;

alter table pago alter column metodo drop not null;
