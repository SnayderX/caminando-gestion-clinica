package com.caminando.sede.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.web.SedeDetalle;
import com.caminando.sede.web.SedeResumen;
import com.caminando.sede.web.SolicitudCrearSede;
import com.caminando.sede.web.SolicitudEditarSede;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion de sedes (RF-02, CU-03; ADR-111). Solo el Administrador la ejecuta
 * (RB-17); esa regla se declara en {@code SedeController}.
 *
 * <p>Hasta el 2026-09-13 era solo lectura (ADR-059, ADR-071): las tres sedes
 * iniciales llegaban por migracion. Desde ADR-111 se crean y editan en
 * pantalla. No hay eliminacion: una sede se desactiva y conserva sus
 * pacientes, citas y movimientos; su codigo forma el codigo de paciente
 * (RB-14) y por eso no cambia una vez creada.
 */
@Service
public class ServicioSede {

    static final String RECURSO_SEDE = "SEDE";
    static final String ACCION_CREADA = "SEDE_CREADA";
    static final String ACCION_EDITADA = "SEDE_EDITADA";
    static final String ACCION_ACTIVADA = "SEDE_ACTIVADA";
    static final String ACCION_DESACTIVADA = "SEDE_DESACTIVADA";

    /** Indice unico del codigo, creado por {@code V1__esquema_inicial.sql}. */
    private static final String INDICE_CODIGO = "uq_sede_codigo";

    private static final Sort ORDEN = Sort.by(Sort.Direction.ASC, "nombre");

    private final SedeRepository sedes;
    private final ServicioAuditoria auditoria;

    public ServicioSede(SedeRepository sedes, ServicioAuditoria auditoria) {
        this.sedes = sedes;
        this.auditoria = auditoria;
    }

    /**
     * Todas las sedes existentes, activas e inactivas, para los selectores de
     * pantalla y para que el Administrador, que no figura en {@code usuario_sede}
     * (ADR-055, ADR-071), pueda elegir cualquiera. Quien ofrece la sede para un
     * registro nuevo debe mirar {@code activa}.
     */
    @Transactional(readOnly = true)
    public List<SedeResumen> listar() {
        return sedes.findAll(ORDEN).stream().map(SedeResumen::desde).toList();
    }

    @Transactional(readOnly = true)
    public SedeDetalle consultar(Long id) {
        return detalle(obtenerObligatoria(id));
    }

    /** Alta (CU-03). Nace activa y con el correlativo de pacientes en cero. */
    @Transactional
    public SedeDetalle crear(SolicitudCrearSede solicitud) {
        // Con quien comparte pacientes se decide aqui y no cambia (ADR-127).
        Sede conQuienComparte = solicitud.idSedeQueComparte() == null
                ? null
                : obtenerObligatoria(solicitud.idSedeQueComparte());
        Sede sede = conQuienComparte == null
                ? new Sede(solicitud.nombre(), solicitud.codigo())
                : new Sede(solicitud.nombre(), solicitud.codigo(), conQuienComparte.getGrupoPacientes());
        sede.setDireccion(solicitud.direccion());
        sede.setTelefono(solicitud.telefono());
        Sede guardada = guardar(sede);
        auditoria.registrar(
                ACCION_CREADA,
                RECURSO_SEDE,
                guardada.getId(),
                "Sede " + guardada.getNombre() + " (" + guardada.getCodigo() + ") creada, "
                        + (conQuienComparte == null
                                ? "sin compartir pacientes."
                                : "comparte pacientes con " + conQuienComparte.getNombre() + "."));
        return detalle(guardada);
    }

    /** Nombre y datos de contacto. El codigo y el estado no se tocan aqui. */
    @Transactional
    public SedeDetalle editar(Long id, SolicitudEditarSede solicitud) {
        Sede sede = obtenerObligatoria(id);
        sede.setNombre(solicitud.nombre());
        sede.setDireccion(solicitud.direccion());
        sede.setTelefono(solicitud.telefono());
        auditoria.registrar(
                ACCION_EDITADA, RECURSO_SEDE, sede.getId(), "Sede " + sede.getNombre() + " (" + sede.getCodigo() + ") editada.");
        return detalle(sede);
    }

    @Transactional
    public SedeDetalle activar(Long id) {
        Sede sede = obtenerObligatoria(id);
        sede.setActiva(true);
        auditoria.registrar(
                ACCION_ACTIVADA, RECURSO_SEDE, sede.getId(), "Sede " + sede.getNombre() + " (" + sede.getCodigo() + ") activada.");
        return detalle(sede);
    }

    /** No existe eliminacion de sedes: se desactiva, y deja de recibir citas y pacientes nuevos. */
    @Transactional
    public SedeDetalle desactivar(Long id) {
        Sede sede = obtenerObligatoria(id);
        sede.setActiva(false);
        auditoria.registrar(
                ACCION_DESACTIVADA,
                RECURSO_SEDE,
                sede.getId(),
                "Sede " + sede.getNombre() + " (" + sede.getCodigo() + ") desactivada: no recibe citas ni pacientes nuevos.");
        return detalle(sede);
    }

    /**
     * Regla de ADR-111 para quien registra algo nuevo en una sede (citas,
     * pacientes): una sede inactiva conserva lo suyo pero no recibe mas.
     */
    public static void exigirActiva(Sede sede) {
        if (!sede.isActiva()) {
            throw new SedeInactivaException(sede.getNombre());
        }
    }

    private Sede obtenerObligatoria(Long id) {
        return sedes.findById(id).orElseThrow(() -> new SedeNoEncontradaException(id));
    }

    /**
     * Escribe vaciando la sesion, de modo que el indice unico del codigo se
     * evalue aqui y no al cerrar la transaccion (mismo patron que
     * {@code ServicioUsuario.guardar}).
     */
    private Sede guardar(Sede sede) {
        try {
            return sedes.saveAndFlush(sede);
        } catch (DataIntegrityViolationException e) {
            if (chocaConElIndiceDelCodigo(e)) {
                throw new CodigoSedeDuplicadoException(sede.getCodigo());
            }
            throw e;
        }
    }

    private static boolean chocaConElIndiceDelCodigo(DataIntegrityViolationException e) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(INDICE_CODIGO)) {
                return true;
            }
            if (causa.getCause() == causa) {
                return false;
            }
        }
        return false;
    }

    private SedeDetalle detalle(Sede sede) {
        return SedeDetalle.desde(sede, sedes.findByGrupoPacientes_IdOrderByCodigoAsc(sede.getGrupoPacientes().getId()));
    }
}
