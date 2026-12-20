package com.caminando.paciente.repository;

import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.domain.TipoDocumento;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {

    /**
     * Busqueda por un unico texto libre sobre codigo, codigo de archivo del
     * sistema anterior (2026-12-12), codigo de archivo nuevo («R-128», pedido
     * del 2026-12-14), DNI, nombres, apellidos,
     * telefono y celular (ADR-069; los telefonos desde la reunion con el
     * cliente del 2026-09-04), acotable a una sede de registro. El patron llega ya
     * normalizado a minusculas y con comodines; nulo trae todos los
     * pacientes. {@code idSedeRegistro} nulo no acota por sede: el filtro es
     * una comodidad del listado. La restriccion de acceso son los grupos
     * (ADR-127): sin {@code todosLosGrupos}, solo los pacientes de
     * {@code idsGrupos}, que no puede venir vacio.
     */
    @EntityGraph(attributePaths = "sedeRegistro")
    @Query("""
            select p from Paciente p
            where (cast(:patron as string) is null
                   or lower(p.codigo) like :patron
                   or lower(p.codigoArchivoAnterior) like :patron
                   or lower(concat(p.letraArchivo, '-', cast(p.numeroArchivo as string))) like :patron
                   or lower(p.dni) like :patron
                   or lower(p.nombres) like :patron
                   or lower(p.apellidos) like :patron
                   or p.telefono like :patron
                   or p.celular like :patron)
              and (:idSedeRegistro is null or p.sedeRegistro.id = :idSedeRegistro)
              and (:todosLosGrupos = true or p.grupoPacientes.id in :idsGrupos)
            """)
    Page<Paciente> buscar(
            @Param("patron") String patron,
            @Param("idSedeRegistro") Long idSedeRegistro,
            @Param("todosLosGrupos") boolean todosLosGrupos,
            @Param("idsGrupos") Collection<Long> idsGrupos,
            Pageable paginacion);

    @EntityGraph(attributePaths = {"sedeRegistro", "especialistaPreferido", "especialistaPreferido.usuario"})
    Optional<Paciente> findConSedeById(Long id);

    /**
     * Ultimo correlativo de archivo dado en la sede para esa letra (reunion
     * del 2026-09-04); cero si todavia no hay ninguno. Se consulta con la sede
     * bloqueada, para que dos altas simultaneas no repitan numero.
     */
    @Query("""
            select coalesce(max(p.numeroArchivo), 0)
            from Paciente p
            where p.sedeRegistro.id = :idSede and p.letraArchivo = :letra
            """)
    int ultimoNumeroArchivo(@Param("idSede") Long idSede, @Param("letra") String letra);

    /**
     * Comprobacion de unicidad del documento en el alta, dentro del grupo
     * (ADR-073, ADR-127): por tipo y numero (decision del 2026-12-10).
     */
    boolean existsByGrupoPacientes_IdAndTipoDocumentoAndDni(Long idGrupo, TipoDocumento tipo, String dni);

    /**
     * Comprobacion de unicidad del DNI en la edicion, dentro del grupo
     * (ADR-073, ADR-127): el propio paciente no cuenta como duplicado de si mismo.
     */
    boolean existsByGrupoPacientes_IdAndTipoDocumentoAndDniAndIdNot(
            Long idGrupo, TipoDocumento tipo, String dni, Long id);

    /**
     * Listado ordenado por ultima cita ascendente (RB-18, ADR-092 paso 6):
     * quienes no vuelven hace mas tiempo primero. HQL no admite una
     * subconsulta cruda en {@code order by}, pero si ordenar por un alias
     * definido en el {@code select}, que es lo que hace esta consulta. Los
     * pacientes sin ninguna cita quedan siempre al final ({@code nulls
     * last}, en las dos direcciones). {@code patron} e {@code idSedeRegistro}
     * nulos traen el listado completo de los grupos visibles, igual que
     * {@link #buscar}.
     *
     * <p>El {@code Pageable} recibido no debe llevar {@code Sort}: el orden
     * ya esta fijado aqui, y un sort adicional podria duplicar la clausula.
     */
    @EntityGraph(attributePaths = "sedeRegistro")
    @Query("""
            select p as paciente,
                   (select max(c.fechaHoraInicio) from Cita c where c.paciente = p) as ultimaCita
            from Paciente p
            where (cast(:patron as string) is null
                   or lower(p.codigo) like :patron
                   or lower(p.codigoArchivoAnterior) like :patron
                   or lower(concat(p.letraArchivo, '-', cast(p.numeroArchivo as string))) like :patron
                   or lower(p.dni) like :patron
                   or lower(p.nombres) like :patron
                   or lower(p.apellidos) like :patron
                   or p.telefono like :patron
                   or p.celular like :patron)
              and (:idSedeRegistro is null or p.sedeRegistro.id = :idSedeRegistro)
              and (:todosLosGrupos = true or p.grupoPacientes.id in :idsGrupos)
            order by ultimaCita asc nulls last, p.codigo asc
            """)
    Page<PacienteConUltimaCita> buscarOrdenadoPorUltimaCitaAsc(
            @Param("patron") String patron,
            @Param("idSedeRegistro") Long idSedeRegistro,
            @Param("todosLosGrupos") boolean todosLosGrupos,
            @Param("idsGrupos") Collection<Long> idsGrupos,
            Pageable paginacion);

    /** Igual que {@link #buscarOrdenadoPorUltimaCitaAsc}, pero descendente. */
    @EntityGraph(attributePaths = "sedeRegistro")
    @Query("""
            select p as paciente,
                   (select max(c.fechaHoraInicio) from Cita c where c.paciente = p) as ultimaCita
            from Paciente p
            where (cast(:patron as string) is null
                   or lower(p.codigo) like :patron
                   or lower(p.codigoArchivoAnterior) like :patron
                   or lower(concat(p.letraArchivo, '-', cast(p.numeroArchivo as string))) like :patron
                   or lower(p.dni) like :patron
                   or lower(p.nombres) like :patron
                   or lower(p.apellidos) like :patron
                   or p.telefono like :patron
                   or p.celular like :patron)
              and (:idSedeRegistro is null or p.sedeRegistro.id = :idSedeRegistro)
              and (:todosLosGrupos = true or p.grupoPacientes.id in :idsGrupos)
            order by ultimaCita desc nulls last, p.codigo asc
            """)
    Page<PacienteConUltimaCita> buscarOrdenadoPorUltimaCitaDesc(
            @Param("patron") String patron,
            @Param("idSedeRegistro") Long idSedeRegistro,
            @Param("todosLosGrupos") boolean todosLosGrupos,
            @Param("idsGrupos") Collection<Long> idsGrupos,
            Pageable paginacion);

    /** Proyeccion de {@link #buscarOrdenadoPorUltimaCitaAsc}/{@code ...Desc}. */
    interface PacienteConUltimaCita {
        Paciente getPaciente();

        Instant getUltimaCita();
    }

    /**
     * De estos pacientes, los que ya tuvieron alguna atencion: una cita
     * {@code ATENDIDO} en Caminando o una visita atendida del sistema anterior
     * (ADR-129). Los demas son pacientes nuevos (decision del 2026-12-08): se
     * calcula en cada consulta, no se guarda.
     */
    @Query("""
            select p.id from Paciente p
            where p.id in :ids
              and (exists (select 1 from Cita c
                           where c.paciente = p and c.estado = com.caminando.cita.domain.EstadoCita.ATENDIDO)
                   or exists (select 1 from VisitaAnterior v
                              where v.paciente = p
                                and v.estado = com.caminando.historialanterior.domain.EstadoVisitaAnterior.ATENDIDA))
            """)
    List<Long> conAlgunaAtencion(@Param("ids") Collection<Long> ids);
}
