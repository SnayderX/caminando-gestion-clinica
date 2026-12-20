package com.caminando.historiaclinica.repository;

import com.caminando.historiaclinica.domain.EvaluacionPodologica;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluacionPodologicaRepository extends JpaRepository<EvaluacionPodologica, Long> {

    /** La evaluacion de una historia, con el especialista que la hizo ya cargado para mostrar su nombre. */
    @EntityGraph(attributePaths = {"especialista", "especialista.usuario", "alteraciones"})
    Optional<EvaluacionPodologica> findConDetalleByHistoria_Id(Long idHistoria);
}
