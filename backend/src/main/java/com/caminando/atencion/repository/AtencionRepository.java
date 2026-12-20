package com.caminando.atencion.repository;

import com.caminando.atencion.domain.Atencion;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AtencionRepository extends JpaRepository<Atencion, Long> {

    @EntityGraph(attributePaths = "cita")
    Optional<Atencion> findByCita_Id(Long idCita);

    /** Con su cita y el paciente, para comprobar a quien pertenece una foto (ADR-097). */
    @EntityGraph(attributePaths = {"cita", "cita.paciente"})
    Optional<Atencion> findConCitaById(Long id);

    /**
     * Atenciones reales del paciente (RF-10, RB-18), mas reciente primero. No
     * hace falta filtrar por estado de la cita: una fila aqui solo existe
     * cuando la cita paso a Atendido (ServicioAtencion.registrar), y ningun
     * camino revierte ese estado.
     */
    @EntityGraph(attributePaths = {"cita", "cita.especialista", "cita.especialista.usuario"})
    List<Atencion> findByCita_Paciente_IdOrderByCita_FechaHoraInicioDesc(Long idPaciente);

    /**
     * Atenciones de varias sedes cuya cita empezo en el intervalo, para el
     * reporte de Atenciones (ADR-116). Los procedimientos (coleccion propia)
     * se recorren despues, dentro de la misma transaccion de solo lectura.
     */
    @EntityGraph(attributePaths = {"cita", "cita.sede", "cita.especialista", "cita.especialista.usuario"})
    @Query("""
            select a from Atencion a
            where a.cita.sede.id in :idsSedes and a.cita.fechaHoraInicio >= :desde and a.cita.fechaHoraInicio < :hasta
            order by a.cita.fechaHoraInicio asc
            """)
    List<Atencion> listarPorSedesEntre(
            @Param("idsSedes") List<Long> idsSedes, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /**
     * Procedimientos que mas registro el especialista desde una fecha, el mas
     * usado primero: se ofrecen arriba al registrar la atencion (2026-12-16).
     */
    @Query("""
            select r.procedimiento.id from Atencion a join a.procedimientos r
            where a.cita.especialista.id = :idEspecialista and a.cita.fechaHoraInicio >= :desde
            group by r.procedimiento.id
            order by count(r) desc, r.procedimiento.id
            """)
    List<Long> procedimientosMasUsadosPor(
            @Param("idEspecialista") Long idEspecialista, @Param("desde") Instant desde, Pageable pagina);

    /** Lo mismo para una cita sin especialista: lo que mas se registra en la sede. */
    @Query("""
            select r.procedimiento.id from Atencion a join a.procedimientos r
            where a.cita.sede.id = :idSede and a.cita.fechaHoraInicio >= :desde
            group by r.procedimiento.id
            order by count(r) desc, r.procedimiento.id
            """)
    List<Long> procedimientosMasUsadosEnSede(
            @Param("idSede") Long idSede, @Param("desde") Instant desde, Pageable pagina);
}
