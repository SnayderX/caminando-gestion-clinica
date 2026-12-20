package com.caminando.documento.repository;

import com.caminando.documento.domain.DocumentoClinico;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentoClinicoRepository extends JpaRepository<DocumentoClinico, Long> {

    /** Documentos de una historia, del mas reciente al mas antiguo. */
    List<DocumentoClinico> findByHistoriaClinicaIdOrderByCreatedAtDescIdDesc(Long idHistoria);

    /** Fotos de una atencion (ADR-097), mas reciente primero. */
    List<DocumentoClinico> findByAtencion_IdOrderByCreatedAtDescIdDesc(Long idAtencion);

    /**
     * Documento dentro de su historia. Se busca por ambos identificadores para
     * que la ruta del paciente no pueda devolver el documento de otro.
     */
    Optional<DocumentoClinico> findByIdAndHistoriaClinicaId(Long id, Long idHistoria);

    /**
     * Documentos de cada paciente indicado, en una sola consulta agrupada:
     * para el aviso de "sin documentos" de la Agenda (RB-13). Un paciente sin
     * ninguno no aparece en el resultado.
     */
    @Query("""
            select d.historiaClinica.paciente.id as idPaciente, count(d) as total
            from DocumentoClinico d
            where d.historiaClinica.paciente.id in :idsPacientes
            group by d.historiaClinica.paciente.id
            """)
    List<ConteoPorPaciente> contarPorPacientes(@Param("idsPacientes") List<Long> idsPacientes);

    /** Proyeccion de {@link #contarPorPacientes}: un paciente y su recuento. */
    interface ConteoPorPaciente {
        Long getIdPaciente();

        long getTotal();
    }
}
