package com.caminando.inventario.repository;

import com.caminando.inventario.domain.Existencia;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExistenciaRepository extends JpaRepository<Existencia, Long> {

    Optional<Existencia> findByProducto_IdAndSede_Id(Long idProducto, Long idSede);

    /**
     * Carga la existencia bloqueando su fila hasta el final de la transaccion:
     * dos movimientos simultaneos del mismo producto en la misma sede no
     * pueden leer la misma cantidad (mismo patron que el correlativo de
     * paciente, ADR-050).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Existencia e where e.producto.id = :idProducto and e.sede.id = :idSede")
    Optional<Existencia> bloquear(@Param("idProducto") Long idProducto, @Param("idSede") Long idSede);

    /** Todas las existencias de una sede, con su producto. */
    @EntityGraph(attributePaths = "producto")
    List<Existencia> findBySede_Id(Long idSede);

    /** Existencias de un producto en todas las sedes, para la ficha del Administrador. */
    @EntityGraph(attributePaths = "sede")
    List<Existencia> findByProducto_Id(Long idProducto);

    /** Productos activos por debajo de su minimo en la sede (RB-30), para los avisos. */
    @EntityGraph(attributePaths = "producto")
    @Query("""
            select e from Existencia e
            where e.sede.id = :idSede and e.cantidad < e.stockMinimo and e.producto.activo = true
            order by e.producto.nombre
            """)
    List<Existencia> bajoMinimoEnSede(@Param("idSede") Long idSede);
}
