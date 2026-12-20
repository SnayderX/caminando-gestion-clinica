-- Receta con productos de venta (decision del 2026-12-10): una linea puede
-- ser un producto del catalogo, con la cantidad que el paciente debe comprar.
-- `medicamento` guarda su nombre, para imprimir la receta como siempre.
alter table receta_linea
    add column producto_id bigint,
    add column cantidad integer,
    add constraint fk_receta_linea_producto foreign key (producto_id) references producto (id),
    add constraint ck_receta_linea_producto check (
        (producto_id is null and cantidad is null) or (producto_id is not null and cantidad > 0));
