package com.caminando.fisioterapia.repository;

import com.caminando.fisioterapia.domain.EvaluacionFisioterapeutica;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluacionFisioterapeuticaRepository extends JpaRepository<EvaluacionFisioterapeutica, Long> {

    /** La evaluacion de una historia, con el especialista que la hizo ya cargado para mostrar su nombre. */
    @EntityGraph(attributePaths = {"especialista", "especialista.usuario"})
    Optional<EvaluacionFisioterapeutica> findConDetalleByHistoria_Id(Long idHistoria);
}
