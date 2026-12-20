package com.caminando.venta.repository;

import com.caminando.venta.domain.Venta;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    /**
     * Carga la venta bloqueando su fila hasta el final de la transaccion, sin
     * traer el pago: quien espere aqui leera el pago despues, ya con el
     * estado que dejo la anulacion anterior. Asi "anular una sola vez" se
     * cumple tambien con dos anulaciones simultaneas (ADR-050).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.id = :id")
    Optional<Venta> bloquear(@Param("id") Long id);

    /** Una venta con todo lo que muestra su detalle. Las lineas se cargan al recorrerlas, en la misma transaccion. */
    @EntityGraph(attributePaths = {"sede", "paciente", "paciente.sedeRegistro", "pago", "registradoPor"})
    Optional<Venta> findConTodoById(Long id);

    /** Ventas de una sede, mas reciente primero, acotadas a un paciente si se indica. */
    @EntityGraph(attributePaths = {"sede", "paciente", "paciente.sedeRegistro", "pago", "registradoPor"})
    @Query(
            value = """
                    select v from Venta v
                    where v.sede.id = :idSede and (:idPaciente is null or v.paciente.id = :idPaciente)
                    order by v.registradoEn desc, v.id desc
                    """,
            countQuery = """
                    select count(v) from Venta v
                    where v.sede.id = :idSede and (:idPaciente is null or v.paciente.id = :idPaciente)
                    """)
    Page<Venta> buscar(@Param("idSede") Long idSede, @Param("idPaciente") Long idPaciente, Pageable paginacion);

    /** Ventas cobradas junto con la atencion de la cita (2026-12-16), la mas antigua primero. */
    @EntityGraph(attributePaths = {"sede", "paciente", "paciente.sedeRegistro", "pago", "registradoPor"})
    List<Venta> findByIdCitaOrderByIdAsc(Long idCita);

    /** Ventas de varias sedes registradas en un intervalo, para el reporte de ventas (ADR-116). */
    @EntityGraph(attributePaths = {"sede", "pago"})
    @Query("""
            select v from Venta v
            where v.sede.id in :idsSedes and v.registradoEn >= :desde and v.registradoEn < :hasta
            order by v.registradoEn asc, v.id asc
            """)
    List<Venta> listarPorSedesEntre(
            @Param("idsSedes") List<Long> idsSedes, @Param("desde") Instant desde, @Param("hasta") Instant hasta);
}
