package com.caminando.historialanterior.repository;

import com.caminando.historialanterior.domain.VisitaAnterior;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Solo consultas: el historial anterior lo escribe la migracion (ADR-129), asi
 * que el repositorio no hereda {@code save} ni {@code delete}.
 */
public interface VisitaAnteriorRepository extends Repository<VisitaAnterior, Long> {

    /** De la mas reciente a la mas antigua; en un mismo dia, por hora, y las sin hora al final. */
    @Query("""
            select v from VisitaAnterior v
            join fetch v.sede
            left join fetch v.servicios
            where v.paciente.id = :idPaciente
            order by v.fecha desc, v.hora desc nulls last, v.id desc
            """)
    List<VisitaAnterior> delPaciente(@Param("idPaciente") Long idPaciente);
}
