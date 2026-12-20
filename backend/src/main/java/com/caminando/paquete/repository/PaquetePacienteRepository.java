package com.caminando.paquete.repository;

import com.caminando.paquete.domain.PaquetePaciente;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaquetePacienteRepository extends JpaRepository<PaquetePaciente, Long> {

    /** Paquetes del paciente, el mas reciente primero (ADR-125). */
    @EntityGraph(attributePaths = {"sede", "asignadoPor", "abandonadoPor"})
    List<PaquetePaciente> findByPaciente_IdOrderByAsignadoEnDescIdDesc(Long idPaciente);

    @EntityGraph(attributePaths = {"sede", "paciente", "asignadoPor", "abandonadoPor"})
    Optional<PaquetePaciente> findConDetalleById(Long id);

    /**
     * Paquetes activos del paciente que incluyen ese procedimiento, el mas
     * antiguo primero: de ahi sale la sesion que consume una atencion
     * (ADR-125; varios procedimientos por paquete desde el 2026-12-10).
     */
    @Query("""
            select distinct p from PaquetePaciente p join p.procedimientos incluido
            where p.paciente.id = :idPaciente
              and incluido.procedimiento.id = :idProcedimiento
              and p.estado = com.caminando.paquete.domain.EstadoPaquete.ACTIVO
            order by p.asignadoEn, p.id
            """)
    List<PaquetePaciente> activosDelProcedimiento(
            @Param("idPaciente") Long idPaciente, @Param("idProcedimiento") Long idProcedimiento);

    /** Procedimientos de los paquetes activos del paciente: los que su atencion puede descontar. */
    @Query("""
            select distinct incluido.procedimiento.id from PaquetePaciente p join p.procedimientos incluido
            where p.paciente.id = :idPaciente
              and p.estado = com.caminando.paquete.domain.EstadoPaquete.ACTIVO
            """)
    List<Long> procedimientosDePaquetesActivos(@Param("idPaciente") Long idPaciente);

    /** Sesiones usadas por paquete: procedimientos realizados que lo apuntan. */
    @Query("""
            select r.paquete.id as idPaquete, count(r) as total
            from Atencion a join a.procedimientos r
            where r.paquete.id in :ids
            group by r.paquete.id
            """)
    List<SesionesPorPaquete> contarSesiones(@Param("ids") Collection<Long> ids);

    /** Sesiones usadas por paquete y procedimiento, para el detalle de cada procedimiento. */
    @Query("""
            select r.paquete.id as idPaquete, r.procedimiento.id as idProcedimiento, count(r) as total
            from Atencion a join a.procedimientos r
            where r.paquete.id in :ids
            group by r.paquete.id, r.procedimiento.id
            """)
    List<SesionesPorProcedimiento> contarSesionesPorProcedimiento(@Param("ids") Collection<Long> ids);

    /**
     * Sesiones de ese procedimiento usadas del paquete sin contar una atencion
     * (la que se esta registrando o corrigiendo).
     */
    @Query("""
            select count(r)
            from Atencion a join a.procedimientos r
            where r.paquete.id = :idPaquete
              and r.procedimiento.id = :idProcedimiento
              and (:idAtencionExcluida is null or a.id <> :idAtencionExcluida)
            """)
    long contarSesionesSin(
            @Param("idPaquete") Long idPaquete,
            @Param("idProcedimiento") Long idProcedimiento,
            @Param("idAtencionExcluida") Long idAtencionExcluida);

    /** Cada sesion usada del paquete, en el orden en que se atendio. */
    @Query("""
            select a.cita.id as idCita, a.cita.fechaHoraInicio as fecha, a.cita.sede.nombre as sede,
                   r.procedimiento.id as idProcedimiento, r.procedimiento.nombre as procedimiento
            from Atencion a join a.procedimientos r
            where r.paquete.id = :idPaquete
            order by a.cita.fechaHoraInicio, a.id
            """)
    List<SesionUsada> sesionesUsadas(@Param("idPaquete") Long idPaquete);

    interface SesionesPorPaquete {
        Long getIdPaquete();

        Long getTotal();
    }

    interface SesionesPorProcedimiento {
        Long getIdPaquete();

        Long getIdProcedimiento();

        Long getTotal();
    }

    interface SesionUsada {
        Long getIdCita();

        Instant getFecha();

        String getSede();

        Long getIdProcedimiento();

        String getProcedimiento();
    }
}
