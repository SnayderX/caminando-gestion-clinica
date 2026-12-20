package com.caminando.fisioterapia.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.cita.domain.Cita;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.fisioterapia.domain.EstadoPlanTratamiento;
import com.caminando.fisioterapia.domain.EvaluacionFisioterapeutica;
import com.caminando.fisioterapia.domain.PlanTratamiento;
import com.caminando.fisioterapia.domain.SesionTratamiento;
import com.caminando.fisioterapia.mapper.FisioterapiaMapper;
import com.caminando.fisioterapia.repository.EvaluacionFisioterapeuticaRepository;
import com.caminando.fisioterapia.repository.PlanTratamientoRepository;
import com.caminando.fisioterapia.repository.SesionTratamientoRepository;
import com.caminando.fisioterapia.web.EvaluacionFisioterapeuticaDetalle;
import com.caminando.fisioterapia.web.PlanTratamientoDetalle;
import com.caminando.fisioterapia.web.PlanesTratamientoDetalle;
import com.caminando.fisioterapia.web.SolicitudCerrarPlanTratamiento;
import com.caminando.fisioterapia.web.SolicitudGuardarEvaluacionFisioterapeutica;
import com.caminando.fisioterapia.web.SolicitudGuardarPlanTratamiento;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.historiaclinica.service.ServicioHistoriaClinica;
import com.caminando.historiaclinica.service.UsuarioSinPerfilDeEspecialistaException;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fisioterapia (Fase 2, ADR-097; RF-25, CU-19): evaluacion inicial, planes de
 * tratamiento y sus sesiones.
 *
 * <p>La evaluacion y los planes los escribe el <b>especialista de
 * Terapia general</b> (antes Fisioterapia, V42): la cuenta autenticada debe tener perfil de especialista y
 * la especialidad {@value #ESPECIALIDAD} entre las suyas (misma logica que
 * RB-27 para los procedimientos). Cualquier usuario autenticado los consulta,
 * como la historia (ADR-077).
 *
 * <p>Las sesiones no se crean aqui por la API: nacen al registrar la atencion
 * de una cita de Fisioterapia con {@code vincularAlPlan}
 * ({@code ServicioAtencion}), que delega en {@link #registrarSesion}.
 */
@Service
public class ServicioFisioterapia {

    public static final String ESPECIALIDAD = "Terapia general";

    static final String RECURSO_HISTORIA = "HISTORIA_CLINICA";
    static final String RECURSO_PLAN = "PLAN_TRATAMIENTO";
    static final String ACCION_EVALUACION = "EVALUACION_FISIOTERAPEUTICA_GUARDADA";
    static final String ACCION_ABRIR = "PLAN_TRATAMIENTO_ABIERTO";
    static final String ACCION_MODIFICAR = "PLAN_TRATAMIENTO_MODIFICADO";
    static final String ACCION_CERRAR = "PLAN_TRATAMIENTO_CERRADO";
    static final String ACCION_SESION = "SESION_TRATAMIENTO_REGISTRADA";

    private final EvaluacionFisioterapeuticaRepository evaluaciones;
    private final PlanTratamientoRepository planes;
    private final SesionTratamientoRepository sesiones;
    private final ServicioHistoriaClinica historias;
    private final EspecialistaRepository especialistas;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final ServicioAuditoria auditoria;
    private final FisioterapiaMapper mapper;

    public ServicioFisioterapia(
            EvaluacionFisioterapeuticaRepository evaluaciones,
            PlanTratamientoRepository planes,
            SesionTratamientoRepository sesiones,
            ServicioHistoriaClinica historias,
            EspecialistaRepository especialistas,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            ServicioAuditoria auditoria,
            FisioterapiaMapper mapper) {
        this.evaluaciones = evaluaciones;
        this.planes = planes;
        this.sesiones = sesiones;
        this.historias = historias;
        this.especialistas = especialistas;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.auditoria = auditoria;
        this.mapper = mapper;
    }

    /**
     * Crea la ficha de evaluacion fisioterapeutica o la reemplaza si ya existe
     * (una por historia, sin versiones), firmada por el fisioterapeuta
     * autenticado.
     */
    @Transactional
    public EvaluacionFisioterapeuticaDetalle guardarEvaluacion(
            Long idPaciente, SolicitudGuardarEvaluacionFisioterapeutica solicitud) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        Especialista especialista = fisioterapeutaActual();

        EvaluacionFisioterapeutica evaluacion = evaluaciones.findConDetalleByHistoria_Id(historia.getId())
                .orElseGet(() -> new EvaluacionFisioterapeutica(historia, especialista, solicitud.fecha()));
        boolean nueva = evaluacion.getId() == null;

        evaluacion.setEspecialista(especialista);
        evaluacion.setFecha(solicitud.fecha());
        evaluacion.setMotivo(solicitud.motivo());
        evaluacion.setZonaAfectada(solicitud.zonaAfectada());
        evaluacion.setInicioEvolucion(solicitud.inicioEvolucion());
        evaluacion.setDolor(solicitud.dolor());
        evaluacion.setRangoMovimiento(solicitud.rangoMovimiento());
        evaluacion.setFuerzaMuscular(solicitud.fuerzaMuscular());
        evaluacion.setPruebasFuncionales(solicitud.pruebasFuncionales());
        evaluacion.setObjetivo(solicitud.objetivo());
        evaluacion.setSesionesPrevistas(solicitud.sesionesPrevistas());

        EvaluacionFisioterapeutica guardada = evaluaciones.saveAndFlush(evaluacion);
        auditoria.registrar(
                ACCION_EVALUACION,
                RECURSO_HISTORIA,
                historia.getId(),
                (nueva ? "Abierta" : "Actualizada") + " por " + especialista.getNombre()
                        + " para el paciente " + historia.getPaciente().getCodigo() + ".");
        return mapper.aEvaluacion(guardada);
    }

    /** Abre un plan de tratamiento; el paciente no puede tener otro activo. */
    @Transactional
    public PlanTratamientoDetalle abrirPlan(Long idPaciente, SolicitudGuardarPlanTratamiento solicitud) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        Especialista especialista = fisioterapeutaActual();
        planes.findByHistoria_IdAndEstado(historia.getId(), EstadoPlanTratamiento.ACTIVO).ifPresent(activo -> {
            throw new PlanTratamientoActivoExistenteException(historia.getPaciente().getCodigo());
        });

        PlanTratamiento plan = planes.saveAndFlush(new PlanTratamiento(
                historia, especialista, solicitud.objetivo(), solicitud.sesionesPrevistas(), solicitud.fechaInicio()));
        auditoria.registrar(
                ACCION_ABRIR,
                RECURSO_PLAN,
                plan.getId(),
                "Paciente " + historia.getPaciente().getCodigo() + ": " + plan.getSesionesPrevistas()
                        + " sesiones previstas, por " + especialista.getNombre() + ".");
        return mapper.aDetalle(plan, List.of());
    }

    /**
     * Cambia objetivo, sesiones previstas y fecha de inicio de un plan activo.
     * Las sesiones previstas no pueden bajar de las ya registradas.
     */
    @Transactional
    public PlanTratamientoDetalle editarPlan(Long idPaciente, Long idPlan, SolicitudGuardarPlanTratamiento solicitud) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        Especialista especialista = fisioterapeutaActual();
        PlanTratamiento plan = planActivo(historia, idPlan);
        List<SesionTratamiento> sesionesDelPlan = sesionesDe(plan);
        if (solicitud.sesionesPrevistas() < sesionesDelPlan.size()) {
            throw new SesionesPrevistasInvalidasException(solicitud.sesionesPrevistas(), sesionesDelPlan.size());
        }

        plan.setObjetivo(solicitud.objetivo());
        plan.setSesionesPrevistas(solicitud.sesionesPrevistas());
        plan.setFechaInicio(solicitud.fechaInicio());
        auditoria.registrar(
                ACCION_MODIFICAR,
                RECURSO_PLAN,
                plan.getId(),
                "Por " + especialista.getNombre() + ": " + plan.getSesionesPrevistas() + " sesiones previstas.");
        return mapper.aDetalle(plan, sesionesDelPlan);
    }

    /**
     * Cierra un plan activo como Completado o Abandonado; abandonar exige
     * motivo. Un plan cerrado no se reabre.
     */
    @Transactional
    public PlanTratamientoDetalle cerrarPlan(Long idPaciente, Long idPlan, SolicitudCerrarPlanTratamiento solicitud) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        Especialista especialista = fisioterapeutaActual();
        PlanTratamiento plan = planActivo(historia, idPlan);
        if (solicitud.estado() == EstadoPlanTratamiento.ACTIVO) {
            throw new CierrePlanInvalidoException("el estado de cierre debe ser Completado o Abandonado");
        }
        if (solicitud.estado() == EstadoPlanTratamiento.ABANDONADO && solicitud.motivo() == null) {
            throw new CierrePlanInvalidoException("abandonar un plan exige indicar el motivo");
        }

        plan.cerrar(solicitud.estado(), solicitud.motivo(), especialista.getUsuario(), Instant.now());
        auditoria.registrar(
                ACCION_CERRAR,
                RECURSO_PLAN,
                plan.getId(),
                solicitud.estado().etiqueta() + " por " + especialista.getNombre()
                        + (solicitud.motivo() == null ? "" : ": " + solicitud.motivo()) + ".");
        return mapper.aDetalle(plan, sesionesDe(plan));
    }

    /** Todos los planes del paciente, mas reciente primero, con sus sesiones. */
    @Transactional(readOnly = true)
    public PlanesTratamientoDetalle consultarPlanes(Long idPaciente) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        List<PlanTratamiento> lista = planes.findByHistoria_IdOrderByFechaInicioDescIdDesc(historia.getId());
        List<Long> ids = lista.stream().map(PlanTratamiento::getId).toList();
        Map<Long, List<SesionTratamiento>> sesionesPorPlan = ids.isEmpty()
                ? Map.of()
                : sesiones.findByPlan_IdInOrderByPlan_IdAscNumeroAsc(ids).stream()
                        .collect(Collectors.groupingBy(sesion -> sesion.getPlan().getId()));
        return new PlanesTratamientoDetalle(
                lista.stream()
                        .map(plan -> mapper.aDetalle(plan, sesionesPorPlan.getOrDefault(plan.getId(), List.of())))
                        .toList(),
                usuarioEsFisioterapeuta(usuarioActual()));
    }

    /**
     * Vincula la atencion como siguiente sesion del plan activo del paciente
     * (RF-25). Exige que el especialista de la cita sea de Fisioterapia y que
     * haya plan activo. Si con esta sesion se alcanzan las previstas, el plan
     * queda Completado en el acto. Se invoca dentro de la transaccion que
     * registra la atencion.
     *
     * @param quien usuario que registra la atencion; queda como quien cerro el plan si se completa
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public SesionTratamiento registrarSesion(Atencion atencion, String evolucion, Usuario quien) {
        Cita cita = atencion.getCita();
        if (cita.getPaciente() == null) {
            throw new SesionNoAplicableException("la cita no tiene paciente");
        }
        if (!esFisioterapeuta(cita.getEspecialista())) {
            throw new SesionNoAplicableException("el especialista de la cita no es de Terapia general");
        }
        PlanTratamiento plan = planes
                .findByHistoria_Paciente_IdAndEstado(cita.getPaciente().getId(), EstadoPlanTratamiento.ACTIVO)
                .orElseThrow(() -> new SesionNoAplicableException("el paciente no tiene un plan de tratamiento activo"));

        int numero = (int) sesiones.countByPlan_Id(plan.getId()) + 1;
        SesionTratamiento sesion = sesiones.save(new SesionTratamiento(plan, atencion, numero, evolucion));
        atencion.vincularSesion(sesion);

        String detalle = "Sesión " + numero + " de " + plan.getSesionesPrevistas()
                + " del paciente " + cita.getPaciente().getCodigo() + ".";
        if (numero >= plan.getSesionesPrevistas()) {
            plan.cerrar(EstadoPlanTratamiento.COMPLETADO, null, quien, Instant.now());
            detalle += " El plan queda completado.";
        }
        auditoria.registrar(ACCION_SESION, RECURSO_PLAN, plan.getId(), detalle);
        return sesion;
    }

    private PlanTratamiento planActivo(HistoriaClinica historia, Long idPlan) {
        PlanTratamiento plan = planes.findConDetalleByIdAndHistoria_Id(idPlan, historia.getId())
                .orElseThrow(() -> new PlanTratamientoNoEncontradoException(idPlan));
        if (!plan.estaActivo()) {
            throw new EstadoPlanInvalidoException(idPlan, plan.getEstado());
        }
        return plan;
    }

    private List<SesionTratamiento> sesionesDe(PlanTratamiento plan) {
        return sesiones.findByPlan_IdInOrderByPlan_IdAscNumeroAsc(List.of(plan.getId()));
    }

    private static boolean esFisioterapeuta(Especialista especialista) {
        return especialista.getEspecialidades().stream()
                .map(Especialidad::getNombre)
                .anyMatch(ESPECIALIDAD::equals);
    }

    private boolean usuarioEsFisioterapeuta(Usuario usuario) {
        return especialistas.findByUsuario_Id(usuario.getId())
                .map(ServicioFisioterapia::esFisioterapeuta)
                .orElse(false);
    }

    /**
     * El especialista autenticado, que ademas debe ser de Fisioterapia. Una
     * cuenta con rol Especialista sin perfil (creada desde Usuarios) no puede;
     * un especialista de otra especialidad, tampoco.
     */
    private Especialista fisioterapeutaActual() {
        Usuario usuario = usuarioActual();
        Especialista especialista = especialistas.findByUsuario_Id(usuario.getId())
                .orElseThrow(() -> new UsuarioSinPerfilDeEspecialistaException(usuario.getIdentificadorAcceso()));
        if (!esFisioterapeuta(especialista)) {
            throw new AccessDeniedException("Solo un especialista de Terapia general puede hacerlo.");
        }
        return especialista;
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
