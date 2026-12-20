package com.caminando.caja.repository;

import com.caminando.caja.domain.CierreCaja;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CierreCajaRepository extends JpaRepository<CierreCaja, Long> {

    boolean existsBySede_IdAndFecha(Long idSede, LocalDate fecha);

    @EntityGraph(attributePaths = {"sede", "cerradoPor"})
    Optional<CierreCaja> findBySede_IdAndFecha(Long idSede, LocalDate fecha);

    @EntityGraph(attributePaths = {"sede", "cerradoPor"})
    Optional<CierreCaja> findConTodoById(Long id);

    /** Cierres de una sede en un rango de fechas, el mas reciente primero. */
    @EntityGraph(attributePaths = {"sede", "cerradoPor"})
    @Query("""
            select c from CierreCaja c
            where c.sede.id = :idSede and c.fecha between :desde and :hasta
            order by c.fecha desc
            """)
    List<CierreCaja> listarPorSedeEntre(
            @Param("idSede") Long idSede, @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
