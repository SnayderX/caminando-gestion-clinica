package com.caminando.pago.repository;

import com.caminando.pago.domain.Pago;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    /**
     * Todos los pagos de una sede registrados en un intervalo (vigentes y
     * anulados), del mas antiguo al mas reciente. La caja recorta el
     * intervalo al dia en la zona de la clinica (ADR-115).
     */
    @EntityGraph(attributePaths = {"sede", "registradoPor", "anuladoPor"})
    @Query("""
            select p from Pago p
            where p.sede.id = :idSede and p.registradoEn >= :desde and p.registradoEn < :hasta
            order by p.registradoEn asc, p.id asc
            """)
    List<Pago> listarPorSedeEntre(
            @Param("idSede") Long idSede, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /**
     * Igual que {@link #listarPorSedeEntre}, pero para varias sedes a la vez:
     * los reportes (ADR-116) recorren el alcance completo del usuario en una
     * sola consulta en lugar de una por sede.
     */
    @EntityGraph(attributePaths = {"sede", "registradoPor", "anuladoPor"})
    @Query("""
            select p from Pago p
            where p.sede.id in :idsSedes and p.registradoEn >= :desde and p.registradoEn < :hasta
            order by p.registradoEn asc, p.id asc
            """)
    List<Pago> listarPorSedesEntre(
            @Param("idsSedes") List<Long> idsSedes, @Param("desde") Instant desde, @Param("hasta") Instant hasta);
}
