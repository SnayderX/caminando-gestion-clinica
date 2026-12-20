package com.caminando.recordatorio.repository;

import com.caminando.recordatorio.domain.RecordatorioPaciente;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecordatorioPacienteRepository extends JpaRepository<RecordatorioPaciente, Long> {

    /** Recordatorios del paciente, el de fecha mas reciente primero. */
    @EntityGraph(attributePaths = {"creadoPor", "hechoPor"})
    List<RecordatorioPaciente> findByPaciente_IdOrderByFechaDescIdDesc(Long idPaciente);

    /**
     * Recordatorios sin hacer cuya fecha ya llego, de los pacientes de la sede:
     * los registrados en ella o con alguna cita en ella (ADR-125).
     */
    @EntityGraph(attributePaths = {"paciente", "paciente.sedeRegistro"})
    @Query("""
            select r from RecordatorioPaciente r
            where r.hechoEn is null
              and r.fecha <= :hoy
              and (r.paciente.sedeRegistro.id = :idSede
                   or exists (select 1 from Cita c where c.paciente = r.paciente and c.sede.id = :idSede))
            order by r.fecha, r.id
            """)
    List<RecordatorioPaciente> pendientesDeLaSede(@Param("idSede") Long idSede, @Param("hoy") LocalDate hoy);
}
