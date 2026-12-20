package com.caminando.fisioterapia.repository;

import com.caminando.fisioterapia.domain.EstadoPlanTratamiento;
import com.caminando.fisioterapia.domain.PlanTratamiento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanTratamientoRepository extends JpaRepository<PlanTratamiento, Long> {

    /** El plan de una historia en un estado dado; con {@code ACTIVO} hay a lo sumo uno (V14). */
    Optional<PlanTratamiento> findByHistoria_IdAndEstado(Long idHistoria, EstadoPlanTratamiento estado);

    /** El plan activo del paciente, para vincularle la sesion al registrar la atencion. */
    Optional<PlanTratamiento> findByHistoria_Paciente_IdAndEstado(Long idPaciente, EstadoPlanTratamiento estado);

    /** Un plan de una historia concreta, con todo lo que la pantalla muestra. */
    @EntityGraph(attributePaths = {"especialista", "especialista.usuario", "cerradoPor"})
    Optional<PlanTratamiento> findConDetalleByIdAndHistoria_Id(Long id, Long idHistoria);

    /** Todos los planes del paciente, mas reciente primero. */
    @EntityGraph(attributePaths = {"especialista", "especialista.usuario", "cerradoPor"})
    List<PlanTratamiento> findByHistoria_IdOrderByFechaInicioDescIdDesc(Long idHistoria);
}
