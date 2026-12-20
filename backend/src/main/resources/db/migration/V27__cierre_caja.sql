-- Cierre de caja diario por sede con arqueo de efectivo (RF-18; decisiones
-- del equipo del 2026-09-13, puntos 7 a 10; ADR-115).
--
-- cierre_caja: una fila por sede y dia. Guarda lo que se firmo en el arqueo
--   (efectivo esperado, efectivo contado, diferencia y total cobrado) para
--   que quede congelado tal como se cerro. Los totales por metodo y por tipo
--   NO se persisten: se recalculan de pago al consultar el cierre, porque un
--   pago es inmutable salvo su anulacion y anular un pago de un dia cerrado
--   solo lo puede hacer el Administrador (auditado). No se reabre ni se
--   edita: no hay updated_at distinto de created_at por diseno, pero se
--   conservan las dos marcas como en el resto del esquema.
--
-- El "dia" de un pago es su registrado_en en la zona horaria de la clinica
-- (caminando.clinica.zona-horaria), no la del servidor: por eso la fecha es
-- un date y la agrupacion la hace el servicio, no la base.

create table cierre_caja (
    id                bigint         generated always as identity primary key,
    sede_id           bigint         not null,
    fecha             date           not null,
    efectivo_esperado numeric(10, 2) not null,
    efectivo_contado  numeric(10, 2) not null,
    diferencia        numeric(10, 2) not null,
    total_cobrado     numeric(10, 2) not null,
    observaciones     text,
    cerrado_por_id    bigint         not null,
    cerrado_en        timestamptz    not null,
    created_at        timestamptz    not null,
    updated_at        timestamptz    not null,
    constraint uq_cierre_caja_sede_fecha unique (sede_id, fecha),
    constraint fk_cierre_caja_sede        foreign key (sede_id)        references sede (id),
    constraint fk_cierre_caja_cerrado_por foreign key (cerrado_por_id) references usuario (id),
    constraint ck_cierre_caja_contado   check (efectivo_contado >= 0),
    constraint ck_cierre_caja_diferencia check (diferencia = efectivo_contado - efectivo_esperado)
);
create index ix_cierre_caja_sede_fecha on cierre_caja (sede_id, fecha desc);
