package com.caminando.cita.repository;

import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.sede.domain.Sede;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CitaRepository extends JpaRepository<Cita, Long> {

    /**
     * La cita bloqueada para cobrarla o anular su pago (ADR-114): dos cobros a
     * la vez no deben dejar dos pagos vigentes, ni dos anulaciones anular dos
     * veces. Mismo patron que {@code VentaRepository.bloquear}.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cita c where c.id = :id")
    Optional<Cita> bloquear(@Param("id") Long id);

    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "procedimientoPrevisto", "pago"})
    Optional<Cita> findConDetalleById(Long id);

    /**
     * Citas del paciente, de cualquier sede (RB-06, RB-23, ADR-066): la ficha
     * del paciente no se restringe por sede, igual que su detalle y su
     * historia clinica.
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "procedimientoPrevisto", "pago"})
    Page<Cita> findByPaciente_IdOrderByFechaHoraInicioDesc(Long idPaciente, Pageable pageable);

    /**
     * Sedes distintas donde el paciente fue atendido de verdad (RB-23): para
     * la tarjeta "Sedes donde se atendió" de su ficha. Solo cuenta {@code
     * ATENDIDO}; una cita cancelada o una inasistencia no son una atencion.
     */
    @Query("""
            select distinct c.sede
            from Cita c
            where c.paciente.id = :idPaciente and c.estado = com.caminando.cita.domain.EstadoCita.ATENDIDO
            """)
    List<Sede> sedesDondeFueAtendido(@Param("idPaciente") Long idPaciente);

    /**
     * Ultima cita del paciente, de cualquier estado (RB-18, ADR-033): como
     * {@code paciente} es nulo solo mientras la cita esta Disponible, esta
     * busqueda ya las excluye sin necesidad de filtrar por estado. Trae todo
     * lo que necesita un {@code CitaResumen} completo (RB-23: la ficha del
     * paciente muestra la sede de esta cita, no solo el especialista).
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "procedimientoPrevisto", "pago"})
    Optional<Cita> findFirstByPaciente_IdOrderByFechaHoraInicioDesc(Long idPaciente);

    /**
     * La cita mas reciente del paciente que ya empezo: la que "quedo" en algo
     * (atendida, no asistio, cancelada, no confirmada). Al registrar la
     * proxima cita se avisa de ella (reunion del 2026-09-04); una cita futura
     * pendiente no cuenta, porque todavia no quedo en nada.
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "pago"})
    Optional<Cita> findFirstByPaciente_IdAndFechaHoraInicioBeforeOrderByFechaHoraInicioDesc(
            Long idPaciente, Instant ahora);

    /**
     * Ultima cita de cada uno de los pacientes indicados, en una sola
     * consulta agrupada (RB-18, ADR-033): el listado de pacientes la usa para
     * la columna "Ultima cita" de una pagina completa (hasta 100 filas) sin
     * una consulta por fila.
     */
    @Query("""
            select c.paciente.id as idPaciente, max(c.fechaHoraInicio) as ultimaCita
            from Cita c
            where c.paciente.id in :idsPacientes
            group by c.paciente.id
            """)
    List<UltimaCitaPorPaciente> buscarUltimaCitaDe(@Param("idsPacientes") List<Long> idsPacientes);

    /**
     * Agenda de una sede (RB-07), con los filtros opcionales de la busqueda:
     * especialista, paciente, estado y rango de fecha de inicio. La gestion
     * global de la agenda es de Recepcion y Administracion (RB-25).
     *
     * <p>Trae ademas las citas de otras sedes cuyo procedimiento previsto es
     * de la especialidad {@code especialidadVisibleEnTodas} (Biomecanica,
     * reunion del 2026-09-04), siempre que el especialista trabaje en esta
     * sede: se dibujan en su columna para que nadie le agende encima. Siguen
     * siendo de la sede que las registro (RB-07): esa las cobra y atiende.
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "procedimientoPrevisto", "pago"})
    @Query("""
            select c from Cita c
            where (c.sede.id = :idSede
                   or (exists (select 1 from Cita c2 join c2.procedimientoPrevisto p join p.especialidades e
                               where c2 = c and e.nombre = :especialidadVisibleEnTodas)
                       and exists (select 1 from Especialista esp join esp.sedes s
                                   where esp = c.especialista and s.id = :idSede)))
              and (:idEspecialista is null or c.especialista.id = :idEspecialista)
              and (:idPaciente is null or c.paciente.id = :idPaciente)
              and (cast(:estado as string) is null or c.estado = :estado)
              and (cast(:desde as Instant) is null or c.fechaHoraInicio >= :desde)
              and (cast(:hasta as Instant) is null or c.fechaHoraInicio < :hasta)
            """)
    Page<Cita> buscarPorSede(
            @Param("idSede") Long idSede,
            @Param("especialidadVisibleEnTodas") String especialidadVisibleEnTodas,
            @Param("idEspecialista") Long idEspecialista,
            @Param("idPaciente") Long idPaciente,
            @Param("estado") EstadoCita estado,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta,
            Pageable paginacion);

    /**
     * Citas propias del especialista, sin restringir por sede: puede trabajar
     * en varias puntualmente (RB-05) y consulta sus propias citas y horarios
     * mediante su usuario (RB-25, ADR-041). Trae tambien las sin asignar de
     * sus sedes: cualquiera de sus podologos puede tomarlas (decision del
     * 2026-12-10).
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "procedimientoPrevisto", "pago"})
    @Query("""
            select c from Cita c
            where (c.especialista.id = :idEspecialista
                   or (c.especialista is null
                       and exists (select 1 from Especialista esp join esp.sedes s
                                   where esp.id = :idEspecialista and s = c.sede)))
              and (cast(:desde as Instant) is null or c.fechaHoraInicio >= :desde)
              and (cast(:hasta as Instant) is null or c.fechaHoraInicio < :hasta)
            """)
    Page<Cita> buscarPorEspecialista(
            @Param("idEspecialista") Long idEspecialista,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta,
            Pageable paginacion);

    /**
     * Todas las citas del especialista en el rango, de cualquier sede y en
     * orden de inicio: la agenda que Recepcion mira al reprogramar para no
     * agendarle encima en otra sede (reunion con el cliente del 2026-09-04).
     * Un dia entero, sin paginar.
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "pago"})
    @Query("""
            select c from Cita c
            where c.especialista.id = :idEspecialista
              and c.fechaHoraInicio >= :desde
              and c.fechaHoraInicio < :hasta
            order by c.fechaHoraInicio
            """)
    List<Cita> listarPorEspecialistaEntre(
            @Param("idEspecialista") Long idEspecialista,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta);

    /**
     * Indica si el especialista ya tiene, en el rango indicado, otra cita que
     * ocupe el horario: evita que quede doblemente ocupado. {@code idExcluida}
     * deja fuera a la propia cita al reprogramar.
     *
     * <p>No ocupan su franja (reunion con el cliente del 2026-10-08, ADR-121):
     * la cancelada, la que no asistio y la Pendiente cuya hora de fin ya paso
     * sin atencion («sin registrar» segun {@code ahora}). Siguen existiendo;
     * solo dejan agendar encima. La Pendiente no confirmada si ocupa desde el
     * 2026-12-12 (ampliacion de ADR-121): para dar su horario hay que
     * cancelarla, y asi dos citas futuras nunca se cruzan.
     */
    @Query("""
            select case when count(c) > 0 then true else false end
            from Cita c
            where c.especialista.id = :idEspecialista
              and c.estado not in (
                  com.caminando.cita.domain.EstadoCita.CANCELADO,
                  com.caminando.cita.domain.EstadoCita.NO_ASISTIO)
              and not (c.estado = com.caminando.cita.domain.EstadoCita.PENDIENTE
                  and c.fechaHoraFin <= :ahora)
              and (:idExcluida is null or c.id <> :idExcluida)
              and c.fechaHoraInicio < :fin
              and c.fechaHoraFin > :inicio
            """)
    boolean existeSolapada(
            @Param("idEspecialista") Long idEspecialista,
            @Param("inicio") Instant inicio,
            @Param("fin") Instant fin,
            @Param("idExcluida") Long idExcluida,
            @Param("ahora") Instant ahora);

    /**
     * Igual que {@link #existeSolapada}, pero dejando fuera varias citas: las
     * de un bloque que se corre juntas (ADR-124) no chocan entre si.
     */
    @Query("""
            select case when count(c) > 0 then true else false end
            from Cita c
            where c.especialista.id = :idEspecialista
              and c.estado not in (
                  com.caminando.cita.domain.EstadoCita.CANCELADO,
                  com.caminando.cita.domain.EstadoCita.NO_ASISTIO)
              and not (c.estado = com.caminando.cita.domain.EstadoCita.PENDIENTE
                  and c.fechaHoraFin <= :ahora)
              and c.id not in :idsExcluidas
              and c.fechaHoraInicio < :fin
              and c.fechaHoraFin > :inicio
            """)
    boolean existeSolapadaFueraDe(
            @Param("idEspecialista") Long idEspecialista,
            @Param("inicio") Instant inicio,
            @Param("fin") Instant fin,
            @Param("idsExcluidas") Collection<Long> idsExcluidas,
            @Param("ahora") Instant ahora);

    /**
     * Bloque que se corre (ADR-124): las citas Disponibles y Pendientes del
     * especialista en la sede que empiezan en {@code [desde, hasta)}.
     */
    @EntityGraph(attributePaths = {"sede", "especialista", "especialista.usuario", "paciente", "paciente.sedeRegistro", "procedimientoPrevisto", "pago"})
    @Query("""
            select c from Cita c
            where c.sede.id = :idSede
              and c.especialista.id = :idEspecialista
              and c.estado in (
                  com.caminando.cita.domain.EstadoCita.DISPONIBLE,
                  com.caminando.cita.domain.EstadoCita.PENDIENTE)
              and c.fechaHoraInicio >= :desde
              and c.fechaHoraInicio < :hasta
            order by c.fechaHoraInicio
            """)
    List<Cita> listarBloque(
            @Param("idSede") Long idSede,
            @Param("idEspecialista") Long idEspecialista,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta);

    /**
     * Recuento por estado de las citas del dia en las sedes indicadas
     * (combinadas), para el resumen de Inicio. Un estado sin ninguna cita ese
     * dia no aparece en el resultado.
     */
    @Query("""
            select c.estado as estado, count(c) as total
            from Cita c
            where c.sede.id in :idsSedes
              and c.fechaHoraInicio >= :desde and c.fechaHoraInicio < :hasta
            group by c.estado
            """)
    List<ConteoPorEstado> resumenPorSedes(
            @Param("idsSedes") List<Long> idsSedes, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /** Igual que {@link #resumenPorSedes}, pero de las citas propias del especialista (RB-25, ADR-041). */
    @Query("""
            select c.estado as estado, count(c) as total
            from Cita c
            where c.especialista.id = :idEspecialista
              and c.fechaHoraInicio >= :desde and c.fechaHoraInicio < :hasta
            group by c.estado
            """)
    List<ConteoPorEstado> resumenPorEspecialista(
            @Param("idEspecialista") Long idEspecialista, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /**
     * Pacientes con alguna cita en la sede dentro del rango indicado, sin
     * repetir (RB-13): son sobre quienes tiene sentido calcular los avisos de
     * la Agenda, no sobre todo el padron de pacientes.
     */
    @Query("""
            select distinct c.paciente.id
            from Cita c
            where c.sede.id = :idSede
              and c.paciente is not null
              and c.fechaHoraInicio >= :desde and c.fechaHoraInicio < :hasta
            """)
    List<Long> idsPacientesConCitaEnSede(
            @Param("idSede") Long idSede, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /**
     * Inasistencias de cada paciente indicado desde la fecha dada, en todas
     * las sedes: es un patron del paciente, no de una sede en particular
     * (RB-13). Un paciente sin ninguna no aparece en el resultado.
     */
    @Query("""
            select c.paciente.id as idPaciente, count(c) as total
            from Cita c
            where c.paciente.id in :idsPacientes
              and c.estado = com.caminando.cita.domain.EstadoCita.NO_ASISTIO
              and c.fechaHoraInicio >= :desde
            group by c.paciente.id
            """)
    List<ConteoPorPaciente> contarInasistenciasDesde(
            @Param("idsPacientes") List<Long> idsPacientes, @Param("desde") Instant desde);

    /**
     * Citas de varias sedes con inicio en el intervalo, con todo lo que
     * necesitan los reportes de Citas y de Biomecanica (ADR-116): sede,
     * paciente, especialista, su usuario, el procedimiento previsto (y sus
     * especialidades, recorridas despues dentro de la transaccion) y el pago.
     */
    @EntityGraph(attributePaths = {"sede", "paciente", "especialista", "especialista.usuario", "procedimientoPrevisto", "pago"})
    @Query("""
            select c from Cita c
            where c.sede.id in :idsSedes and c.fechaHoraInicio >= :desde and c.fechaHoraInicio < :hasta
            order by c.fechaHoraInicio asc
            """)
    List<Cita> listarPorSedesEntre(
            @Param("idsSedes") List<Long> idsSedes, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /** Proyeccion de {@link #buscarUltimaCitaDe}: un paciente y su cita mas reciente. */
    /**
     * De estas citas, las de un paciente que ya se habia atendido antes: con
     * una cita {@code ATENDIDO} que empezo antes que ella, o con una visita
     * atendida del sistema anterior (ADR-129), que es toda anterior. Las demas
     * son la primera vez del paciente: la agenda las marca como paciente nuevo
     * (decision del 2026-12-08). Asi la marca de una cita ya atendida no
     * desaparece al atenderla.
     */
    @Query("""
            select c.id from Cita c
            where c.id in :ids
              and (exists (select 1 from Cita previa
                           where previa.paciente = c.paciente
                             and previa.estado = com.caminando.cita.domain.EstadoCita.ATENDIDO
                             and previa.fechaHoraInicio < c.fechaHoraInicio)
                   or exists (select 1 from VisitaAnterior v
                              where v.paciente = c.paciente
                                and v.estado = com.caminando.historialanterior.domain.EstadoVisitaAnterior.ATENDIDA))
            """)
    List<Long> dePacientesYaAtendidos(@Param("ids") Collection<Long> ids);

    interface UltimaCitaPorPaciente {
        Long getIdPaciente();

        Instant getUltimaCita();
    }

    /** Proyeccion de {@link #resumenPorSedes}/{@link #resumenPorEspecialista}: un estado y su recuento. */
    interface ConteoPorEstado {
        EstadoCita getEstado();

        long getTotal();
    }

    /** Proyeccion de {@link #contarInasistenciasDesde}: un paciente y su recuento. */
    interface ConteoPorPaciente {
        Long getIdPaciente();

        long getTotal();
    }
}
