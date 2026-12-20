package com.caminando.historiaclinica.repository;

import com.caminando.historiaclinica.domain.HistoriaClinica;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriaClinicaRepository extends JpaRepository<HistoriaClinica, Long> {

    /**
     * Historia del paciente indicado. Trae el paciente y su sede de registro
     * porque la pantalla los muestra como cabecera.
     */
    @EntityGraph(attributePaths = {"paciente", "paciente.sedeRegistro"})
    Optional<HistoriaClinica> findConPacienteByPacienteId(Long idPaciente);

    boolean existsByPacienteId(Long idPaciente);
}
