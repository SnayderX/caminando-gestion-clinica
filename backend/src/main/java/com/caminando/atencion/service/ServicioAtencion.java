package com.caminando.atencion.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.domain.ProcedimientoRealizado;
import com.caminando.atencion.mapper.AtencionMapper;
import com.caminando.atencion.repository.AtencionRepository;
import com.caminando.atencion.web.AtencionDetalle;
import com.caminando.atencion.web.ProcedimientosSugeridos;
import com.caminando.atencion.web.SolicitudCorregirEspecialista;
import com.caminando.atencion.web.SolicitudRegistrarAtencion;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.web.CitaDetalle;
import com.caminando.cita.service.AlcanceCitas;
import com.caminando.cita.service.ServicioCita;
import com.caminando.documento.repository.DocumentoClinicoRepository;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.fisioterapia.domain.SesionTratamiento;
import com.caminando.fisioterapia.service.ServicioFisioterapia;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.paquete.domain.PaquetePaciente;
import com.caminando.paquete.service.ServicioPaquetes;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.service.ProcedimientoNoAplicableException;
import com.caminando.procedimiento.service.ServicioProcedimiento;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro y correccion de la atencion de una cita (RF-10; CU-10; ADR-097).
 *
 * <p>Registrarla la pueden hacer el Especialista, Recepcion y Administracion
 * (ADR-094); corregirla, el especialista de la cita y quien la registro
 * (RB-32). Los procedimientos deben estar activos y ser de alguna
 * especialidad del especialista de la cita (RB-27).
 *
 * <p>Si la solicitud lo pide, la atencion se vincula como siguiente sesion
 * del plan de tratamiento de Fisioterapia activo del paciente (RF-25); las
 * reglas de esa sesion las aplica {@link ServicioFisioterapia}.
 */
@Service
public class ServicioAtencion {

    static final String RECURSO = "CITA";
    static final String ACCION_REGISTRAR = "CITA_ATENCION_REGISTRADA";
    static final String ACCION_MODIFICAR = "CITA_ATENCION_MODIFICADA";
    static final String ACCION_CORREGIR_ESPECIALISTA = "CITA_ATENCION_ESPECIALISTA_CORREGIDO";

    /** Cuantos dias atras se cuentan los procedimientos mas usados, y cuantos se sugieren. */
    static final Duration VENTANA_MAS_USADOS = Duration.ofDays(90);

    static final int CUANTOS_MAS_USADOS = 8;

    private final AtencionRepository atenciones;
    private final ServicioCita citas;
    private final ServicioProcedimiento procedimientos;
    private final ServicioFisioterapia fisioterapia;
    private final ServicioInventario inventario;
    private final DocumentoClinicoRepository documentos;
    private final EspecialistaRepository especialistas;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final AlcanceCitas alcance;
    private final AtencionMapper mapper;
    private final ServicioAuditoria auditoria;
    private final ServicioPaquetes paquetes;

    public ServicioAtencion(
            AtencionRepository atenciones,
            ServicioCita citas,
            ServicioProcedimiento procedimientos,
            ServicioFisioterapia fisioterapia,
            ServicioInventario inventario,
            DocumentoClinicoRepository documentos,
            EspecialistaRepository especialistas,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            AlcanceCitas alcance,
            AtencionMapper mapper,
            ServicioAuditoria auditoria,
            ServicioPaquetes paquetes) {
        this.atenciones = atenciones;
        this.citas = citas;
        this.procedimientos = procedimientos;
        this.fisioterapia = fisioterapia;
        this.inventario = inventario;
        this.documentos = documentos;
        this.especialistas = especialistas;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.alcance = alcance;
        this.mapper = mapper;
        this.auditoria = auditoria;
        this.paquetes = paquetes;
    }

    /**
     * Registra la atencion de una cita {@code PENDIENTE} y la transiciona a
     * {@code ATENDIDO} (RB-09, ADR-037), en la misma transaccion.
     */
    @Transactional
    public AtencionDetalle registrar(Long idCita, SolicitudRegistrarAtencion solicitud) {
        Cita cita = citas.marcarAtendido(idCita);
        Usuario quien = usuarioActual();
        Atencion atencion = new Atencion(cita, solicitud.observacion(), quien);
        Set<PaquetePaciente> paquetesAfectados = aplicar(atencion, solicitud);
        Atencion guardada = atenciones.save(atencion);
        paquetes.recalcularEstados(paquetesAfectados);
        if (solicitud.vincularAlPlan()) {
            fisioterapia.registrarSesion(guardada, solicitud.evolucion(), quien);
        }
        inventario.consumirPorAtencion(guardada, solicitud.insumos(), quien, "Atención de la cita " + idCita + ".");
        auditoria.registrar(
                ACCION_REGISTRAR,
                RECURSO,
                idCita,
                "Especialista de la cita: " + cita.getEspecialista().getNombre() + "; "
                        + solicitud.idsProcedimientos().size() + " procedimientos.");
        return mapper.aDetalle(guardada, fotosDe(guardada), true, paquetes.numeroDeSesion(guardada));
    }

    /**
     * Corrige una atencion ya registrada (RB-32): solo el especialista de la
     * cita o quien la registro. Reemplaza el contenido entero; el texto
     * anterior no se conserva, pero queda quien y cuando en la atencion y en
     * auditoria.
     */
    @Transactional
    public AtencionDetalle editar(Long idCita, SolicitudRegistrarAtencion solicitud) {
        Atencion atencion = obtenerPorCita(idCita);
        Usuario quien = usuarioActual();
        if (!puedeEditar(atencion, quien)) {
            throw new AccessDeniedException("Solo el especialista de la cita o quien registró la atención pueden corregirla.");
        }
        atencion.setObservacion(solicitud.observacion());
        paquetes.recalcularEstados(aplicar(atencion, solicitud));
        // Una sesion ya vinculada no se desvincula (la numeracion del plan no
        // admite huecos): solo se corrige su evolucion.
        SesionTratamiento sesion = atencion.getSesion();
        if (sesion != null) {
            sesion.setEvolucion(solicitud.evolucion());
        } else if (solicitud.vincularAlPlan()) {
            fisioterapia.registrarSesion(atencion, solicitud.evolucion(), quien);
        }
        inventario.consumirPorAtencion(
                atencion, solicitud.insumos(), quien, "Corrección de la atención de la cita " + idCita + ".");
        atencion.marcarModificada(quien, Instant.now());
        auditoria.registrar(
                ACCION_MODIFICAR,
                RECURSO,
                idCita,
                "Corregida por " + quien.getNombreParaMostrar() + "; "
                        + solicitud.idsProcedimientos().size() + " procedimientos.");
        return mapper.aDetalle(atencion, fotosDe(atencion), true, paquetes.numeroDeSesion(atencion));
    }

    @Transactional(readOnly = true)
    public AtencionDetalle consultarPorCita(Long idCita) {
        Atencion atencion = obtenerPorCita(idCita);
        return mapper.aDetalle(
                atencion, fotosDe(atencion), puedeEditar(atencion, usuarioActual()), paquetes.numeroDeSesion(atencion));
    }

    /**
     * Corrige quien atendio la cita (pedido de la clinica del 2026-12-16).
     * Las reglas de la cita (estado, dia, cruce) las aplica {@link
     * ServicioCita#corregirQuienAtendio}; aqui, que lo ya registrado siga
     * siendo coherente: los procedimientos deben ser de alguna especialidad
     * del nuevo especialista (RB-27). Si no, se rechaza todo y la historia no
     * queda con un procedimiento ajeno a quien lo hizo.
     */
    @Transactional
    public CitaDetalle corregirEspecialista(Long idCita, SolicitudCorregirEspecialista solicitud) {
        Atencion atencion = obtenerPorCita(idCita);
        String anterior = atencion.getCita().getEspecialista() == null
                ? "sin asignar"
                : atencion.getCita().getEspecialista().getNombre();
        // Primero lo registrado, antes de tocar la cita. Un id inexistente lo rechaza la cita.
        especialistas.findById(solicitud.idEspecialista()).ifPresent(nuevo -> {
            Set<Long> especialidades =
                    nuevo.getEspecialidades().stream().map(Especialidad::getId).collect(Collectors.toSet());
            for (ProcedimientoRealizado realizado : atencion.getProcedimientos()) {
                if (!realizado.getProcedimiento().esDeAlgunaDe(especialidades)) {
                    throw new ProcedimientoNoAplicableException(
                            realizado.getProcedimiento().getNombre(),
                            "no es de la especialidad de " + nuevo.getNombre());
                }
            }
        });
        CitaDetalle detalle = citas.corregirQuienAtendio(idCita, solicitud.idEspecialista(), solicitud.aceptaCruce());
        auditoria.registrar(
                ACCION_CORREGIR_ESPECIALISTA,
                RECURSO,
                idCita,
                "De " + anterior + " a " + atencion.getCita().getEspecialista().getNombre() + ".");
        return detalle;
    }

    /**
     * Procedimientos a ofrecer primero al registrar la atencion de la cita
     * (2026-12-16): los de los paquetes activos del paciente y los mas usados
     * por su especialista. Solo ids: no expone datos de otras atenciones.
     */
    @Transactional(readOnly = true)
    public ProcedimientosSugeridos sugeridosParaCita(Long idCita) {
        Cita cita = citas.obtenerObligatoria(idCita);
        List<Long> delPaquete = cita.getPaciente() == null
                ? List.of()
                : paquetes.procedimientosConPaqueteActivo(cita.getPaciente().getId());
        Instant desde = Instant.now().minus(VENTANA_MAS_USADOS);
        PageRequest primeros = PageRequest.of(0, CUANTOS_MAS_USADOS);
        List<Long> masUsados = cita.getEspecialista() == null
                ? atenciones.procedimientosMasUsadosEnSede(cita.getSede().getId(), desde, primeros)
                : atenciones.procedimientosMasUsadosPor(cita.getEspecialista().getId(), desde, primeros);
        return new ProcedimientosSugeridos(delPaquete, masUsados);
    }

    /** La atencion de una cita, para que otros modulos (fotos) la vinculen. */
    @Transactional(readOnly = true)
    public Atencion obtenerPorCita(Long idCita) {
        Atencion atencion = atenciones.findByCita_Id(idCita).orElseThrow(() -> new AtencionNoEncontradaException(idCita));
        // La atencion y sus recetas son del paciente de la cita: de otro grupo, no existen (ADR-127).
        alcance.exigirVisible(atencion.getCita());
        return atencion;
    }

    /**
     * Vuelca la solicitud en la atencion y le asigna las sesiones de paquete
     * (ADR-125); devuelve los paquetes cuyo uso pudo cambiar.
     */
    private Set<PaquetePaciente> aplicar(Atencion atencion, SolicitudRegistrarAtencion solicitud) {
        atencion.setDiagnostico(solicitud.diagnostico());
        atencion.setIndicaciones(solicitud.indicaciones());
        atencion.setDolorInicio(solicitud.dolorInicio());
        atencion.setProximaCitaDias(solicitud.proximaCitaDias());

        Set<Long> especialidadesDelEspecialista = atencion.getCita().getEspecialista().getEspecialidades().stream()
                .map(Especialidad::getId)
                .collect(Collectors.toSet());
        // Lo que ya consumia una sesion la conserva al corregir la atencion.
        Map<Long, PaquetePaciente> paqueteAnterior = new HashMap<>();
        for (ProcedimientoRealizado realizado : atencion.getProcedimientos()) {
            if (realizado.getPaquete() != null) {
                paqueteAnterior.put(realizado.getProcedimiento().getId(), realizado.getPaquete());
            }
        }
        atencion.getProcedimientos().clear();
        for (Long idProcedimiento : new java.util.LinkedHashSet<>(solicitud.idsProcedimientos())) {
            Procedimiento procedimiento = procedimientos.obtener(idProcedimiento);
            if (!procedimiento.isActivo()) {
                throw new ProcedimientoNoAplicableException(procedimiento.getNombre(), "está desactivado");
            }
            // RB-27 desde la reunion del 2026-09-04: basta con que compartan una especialidad.
            if (!procedimiento.esDeAlgunaDe(especialidadesDelEspecialista)) {
                throw new ProcedimientoNoAplicableException(
                        procedimiento.getNombre(), "no es de la especialidad del especialista de la cita");
            }
            // Precio congelado al registrar o corregir (ADR-103): sin precio de referencia, cero.
            BigDecimal precio = procedimiento.getPrecioReferencia() == null
                    ? BigDecimal.ZERO
                    : procedimiento.getPrecioReferencia();
            atencion.getProcedimientos().add(new ProcedimientoRealizado(procedimiento, precio));
        }
        return paquetes.asignarSesiones(atencion, paqueteAnterior);
    }

    /** RB-32: el especialista de la cita (por su perfil, no por su rol) o quien la registro. */
    private boolean puedeEditar(Atencion atencion, Usuario quien) {
        if (atencion.getRegistradaPor() != null && atencion.getRegistradaPor().getId().equals(quien.getId())) {
            return true;
        }
        return especialistas.findByUsuario_Id(quien.getId())
                .map(especialista -> especialista.getId().equals(atencion.getCita().getEspecialista().getId()))
                .orElse(false);
    }

    private java.util.List<com.caminando.documento.domain.DocumentoClinico> fotosDe(Atencion atencion) {
        return documentos.findByAtencion_IdOrderByCreatedAtDescIdDesc(atencion.getId());
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
