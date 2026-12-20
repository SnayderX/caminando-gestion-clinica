package com.caminando.inventario.repository;

import com.caminando.inventario.domain.MovimientoInventario;
import com.caminando.inventario.domain.TipoMovimiento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {

    /** Historial de una sede, mas reciente primero, acotado a un producto y a un tipo si se indican. */
    @EntityGraph(attributePaths = {"producto", "sede", "registradoPor", "sedeContraparte", "venta"})
    @Query(
            value = """
                    select m from MovimientoInventario m
                    where m.sede.id = :idSede
                      and (:idProducto is null or m.producto.id = :idProducto)
                      and (:tipo is null or m.tipo = :tipo)
                    order by m.registradoEn desc, m.id desc
                    """,
            countQuery = """
                    select count(m) from MovimientoInventario m
                    where m.sede.id = :idSede
                      and (:idProducto is null or m.producto.id = :idProducto)
                      and (:tipo is null or m.tipo = :tipo)
                    """)
    Page<MovimientoInventario> buscar(
            @Param("idSede") Long idSede,
            @Param("idProducto") Long idProducto,
            @Param("tipo") TipoMovimiento tipo,
            Pageable paginacion);
}
