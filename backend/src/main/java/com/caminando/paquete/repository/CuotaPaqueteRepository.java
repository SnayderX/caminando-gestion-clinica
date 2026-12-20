package com.caminando.paquete.repository;

import com.caminando.paquete.domain.CuotaPaquete;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CuotaPaqueteRepository extends JpaRepository<CuotaPaquete, Long> {

    /** Cuotas de varios paquetes con su pago, en orden: para la ficha del paciente. */
    @EntityGraph(attributePaths = {"pago"})
    @Query("select c from CuotaPaquete c where c.paquete.id in :ids order by c.paquete.id, c.numero")
    List<CuotaPaquete> deLosPaquetes(@Param("ids") Collection<Long> ids);

    @EntityGraph(attributePaths = {"pago", "paquete", "paquete.sede", "paquete.paciente"})
    Optional<CuotaPaquete> findByPaquete_IdAndNumero(Long idPaquete, int numero);

    /**
     * Cuotas sin pago vigente de los paquetes vendidos en la sede que vencen
     * hasta {@code hasta}: las vencidas y las por vencer, para los Avisos
     * (ADR-125). Las de un paquete abandonado tambien: se siguen debiendo.
     */
    @EntityGraph(attributePaths = {"paquete", "paquete.paciente", "paquete.paciente.sedeRegistro", "pago"})
    @Query("""
            select c from CuotaPaquete c
            left join c.pago pago
            where c.paquete.sede.id = :idSede
              and c.venceEl <= :hasta
              and (pago is null or pago.estado = com.caminando.pago.domain.EstadoPago.ANULADO)
            order by c.venceEl, c.id
            """)
    List<CuotaPaquete> impagasDeLaSedeHasta(@Param("idSede") Long idSede, @Param("hasta") LocalDate hasta);
}
