package com.caminando.audit;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegistroAuditoriaRepository extends JpaRepository<RegistroAuditoria, Long> {

    /** Acciones registradas sobre un recurso concreto, de la mas reciente a la mas antigua. */
    List<RegistroAuditoria> findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc(
            String tipoRecurso, Long idRecurso);

    /**
     * Consulta de la pantalla de auditoria (CU-20). El rango de fechas siempre
     * llega informado (el servicio pone los extremos si faltan) para no atar
     * un {@code null} a una columna de fecha; el resto de filtros es opcional.
     * {@code identificador} llega ya en minusculas y con comodines.
     */
    @Query(
            value = """
                    select r from RegistroAuditoria r
                    where r.ocurridoEn >= :desde and r.ocurridoEn < :hasta
                      and (:identificador is null or lower(r.identificadorAcceso) like :identificador)
                      and (:accion is null or r.accion = :accion)
                      and (:tipoRecurso is null or r.tipoRecurso = :tipoRecurso)
                      and (:idRecurso is null or r.idRecurso = :idRecurso)
                    order by r.ocurridoEn desc, r.id desc
                    """,
            countQuery = """
                    select count(r) from RegistroAuditoria r
                    where r.ocurridoEn >= :desde and r.ocurridoEn < :hasta
                      and (:identificador is null or lower(r.identificadorAcceso) like :identificador)
                      and (:accion is null or r.accion = :accion)
                      and (:tipoRecurso is null or r.tipoRecurso = :tipoRecurso)
                      and (:idRecurso is null or r.idRecurso = :idRecurso)
                    """)
    Page<RegistroAuditoria> buscar(
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta,
            @Param("identificador") String identificador,
            @Param("accion") String accion,
            @Param("tipoRecurso") String tipoRecurso,
            @Param("idRecurso") Long idRecurso,
            Pageable paginacion);

    @Query("select distinct r.accion from RegistroAuditoria r order by r.accion")
    List<String> accionesDistintas();

    @Query("select distinct r.tipoRecurso from RegistroAuditoria r order by r.tipoRecurso")
    List<String> tiposRecursoDistintos();
}
