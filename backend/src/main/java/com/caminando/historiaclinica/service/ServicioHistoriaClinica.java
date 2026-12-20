package com.caminando.historiaclinica.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.repository.AtencionRepository;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.fisioterapia.domain.EvaluacionFisioterapeutica;
import com.caminando.fisioterapia.repository.EvaluacionFisioterapeuticaRepository;
import com.caminando.historiaclinica.domain.AlteracionEnPie;
import com.caminando.historiaclinica.domain.AlteracionPie;
import com.caminando.historiaclinica.domain.CondicionClinica;
import com.caminando.historiaclinica.domain.EstadoPulsos;
import com.caminando.historiaclinica.domain.EvaluacionPodologica;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.historiaclinica.domain.Pie;
import com.caminando.historiaclinica.domain.RiesgoPieDiabetico;
import com.caminando.historiaclinica.domain.Sensibilidad;
import com.caminando.historiaclinica.domain.TipoAlergia;
import com.caminando.historiaclinica.domain.TipoPie;
import com.caminando.historiaclinica.mapper.HistoriaClinicaMapper;
import com.caminando.historiaclinica.repository.CondicionClinicaRepository;
import com.caminando.historiaclinica.repository.EvaluacionPodologicaRepository;
import com.caminando.historiaclinica.repository.HistoriaClinicaRepository;
import com.caminando.historiaclinica.repository.TipoAlergiaRepository;
import com.caminando.historiaclinica.web.AntecedentesDetalle;
import com.caminando.historiaclinica.web.CatalogoHistoriaClinica;
import com.caminando.historiaclinica.web.CatalogoItem;
import com.caminando.historiaclinica.web.EvaluacionPodologicaDetalle;
import com.caminando.historiaclinica.web.HistoriaClinicaDetalle;
import com.caminando.historiaclinica.web.SolicitudActualizarAntecedentes;
import com.caminando.historiaclinica.web.SolicitudGuardarEvaluacionPodologica;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.parametro.service.ServicioParametros;
import com.caminando.paciente.service.PacienteNoEncontradoException;
import com.caminando.security.ContextoSeguridad;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones sobre la historia clinica del paciente (RF-11, RF-24).
 *
 * <p>La consulta no se restringe por sede: el paciente puede atenderse en
 * cualquiera (RB-06, RB-23, ADR-066). Las reglas por rol de las escrituras
 * (antecedentes: Especialista, Recepcion y Administracion; evaluacion: solo
 * Especialista) se declaran en {@code HistoriaClinicaController}.
 *
 * <p>El podologo de la ultima cita y las atenciones (RB-18, ADR-033) son
 * lecturas puras, sin ninguna regla que aplicar, asi que este servicio
 * consulta {@link CitaRepository} y {@link AtencionRepository} directamente
 * en vez de pasar por {@code ServicioCita}/{@code ServicioAtencion} (que
 * existen para aplicar reglas que aqui no hacen falta) — igual que ya hace
 * con {@link PacienteRepository}.
 */
@Service
public class ServicioHistoriaClinica {

    static final String RECURSO = "HISTORIA_CLINICA";
    static final String ACCION_ANTECEDENTES = "ANTECEDENTES_ACTUALIZADOS";
    static final String ACCION_EVALUACION = "EVALUACION_PODOLOGICA_GUARDADA";

    private final HistoriaClinicaRepository historias;
    private final PacienteRepository pacientes;
    private final CitaRepository citas;
    private final AtencionRepository atenciones;
    private final CondicionClinicaRepository condiciones;
    private final TipoAlergiaRepository alergias;
    private final EvaluacionPodologicaRepository evaluaciones;
    private final EvaluacionFisioterapeuticaRepository evaluacionesFisioterapeuticas;
    private final EspecialistaRepository especialistas;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final AlcancePacientes alcance;
    private final ServicioAuditoria auditoria;
    private final HistoriaClinicaMapper mapper;
    private final ServicioParametros parametros;

    public ServicioHistoriaClinica(
            HistoriaClinicaRepository historias,
            PacienteRepository pacientes,
            CitaRepository citas,
            AtencionRepository atenciones,
            CondicionClinicaRepository condiciones,
            TipoAlergiaRepository alergias,
            EvaluacionPodologicaRepository evaluaciones,
            EvaluacionFisioterapeuticaRepository evaluacionesFisioterapeuticas,
            EspecialistaRepository especialistas,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            AlcancePacientes alcance,
            ServicioAuditoria auditoria,
            HistoriaClinicaMapper mapper,
            ServicioParametros parametros) {
        this.historias = historias;
        this.pacientes = pacientes;
        this.citas = citas;
        this.atenciones = atenciones;
        this.condiciones = condiciones;
        this.alergias = alergias;
        this.evaluaciones = evaluaciones;
        this.evaluacionesFisioterapeuticas = evaluacionesFisioterapeuticas;
        this.especialistas = especialistas;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.alcance = alcance;
        this.auditoria = auditoria;
        this.mapper = mapper;
        this.parametros = parametros;
    }

    /**
     * Abre la historia del paciente recien registrado. Se invoca dentro de la
     * transaccion del alta, de modo que un paciente nunca queda sin historia
     * (ADR-038).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public HistoriaClinica abrirPara(Paciente paciente) {
        return historias.save(new HistoriaClinica(paciente));
    }

    /**
     * Historia clinica del paciente indicado, con sus atenciones, el
     * podologo de la ultima cita, las sedes donde se atendio (RB-23), sus
     * inasistencias recientes (ventana del umbral de Parametros, ADR-112),
     * los antecedentes y la evaluacion inicial si existe.
     */
    @Transactional(readOnly = true)
    public HistoriaClinicaDetalle consultarPorPaciente(Long idPaciente) {
        HistoriaClinica historia = obtenerDe(idPaciente);
        Cita ultimaCita = citas.findFirstByPaciente_IdOrderByFechaHoraInicioDesc(idPaciente).orElse(null);
        Cita ultimaCitaPasada = citas
                .findFirstByPaciente_IdAndFechaHoraInicioBeforeOrderByFechaHoraInicioDesc(idPaciente, Instant.now())
                .orElse(null);
        List<Atencion> atencionesDelPaciente =
                atenciones.findByCita_Paciente_IdOrderByCita_FechaHoraInicioDesc(idPaciente);
        List<Sede> sedesDondeSeAtendio = citas.sedesDondeFueAtendido(idPaciente);
        long inasistenciasRecientes = citas
                .contarInasistenciasDesde(List.of(idPaciente), parametros.desdeInasistenciasRecientes())
                .stream()
                .findFirst()
                .map(CitaRepository.ConteoPorPaciente::getTotal)
                .orElse(0L);
        EvaluacionPodologica evaluacion = evaluaciones.findConDetalleByHistoria_Id(historia.getId()).orElse(null);
        EvaluacionFisioterapeutica evaluacionFisioterapeutica =
                evaluacionesFisioterapeuticas.findConDetalleByHistoria_Id(historia.getId()).orElse(null);
        return mapper.aDetalle(
                historia,
                ultimaCita,
                ultimaCitaPasada,
                atencionesDelPaciente,
                sedesDondeSeAtendio,
                inasistenciasRecientes,
                parametros.mesesInasistencias(),
                parametros.umbralInasistencias(),
                evaluacion,
                evaluacionFisioterapeutica);
    }

    /**
     * Reemplaza el bloque de antecedentes entero (RF-24) y deja constancia de
     * quien lo hizo: en la propia historia, para mostrarlo, y en auditoria
     * (RF-22). Un codigo que no esta en la lista fija se rechaza.
     */
    @Transactional
    public AntecedentesDetalle actualizarAntecedentes(Long idPaciente, SolicitudActualizarAntecedentes solicitud) {
        HistoriaClinica historia = obtenerDe(idPaciente);

        historia.getCondiciones().clear();
        for (String codigo : solicitud.codigosCondiciones()) {
            CondicionClinica condicion = condiciones.findByCodigo(codigo)
                    .orElseThrow(() -> new CondicionClinicaNoEncontradaException(codigo));
            historia.getCondiciones().add(condicion);
        }
        historia.getAlergias().clear();
        for (String codigo : solicitud.codigosAlergias()) {
            TipoAlergia alergia = alergias.findByCodigo(codigo)
                    .orElseThrow(() -> new TipoAlergiaNoEncontradoException(codigo));
            historia.getAlergias().add(alergia);
        }
        historia.setAlergiaOtra(solicitud.alergiaOtra());
        historia.setMedicacionActual(solicitud.medicacionActual());
        historia.setAntecedentesOtros(solicitud.antecedentesOtros());
        historia.setObservaciones(solicitud.observaciones());
        historia.setPeso(solicitud.peso());
        historia.setEstatura(solicitud.estatura());
        historia.marcarAntecedentesModificados(usuarioActual(), Instant.now());

        auditoria.registrar(
                ACCION_ANTECEDENTES,
                RECURSO,
                historia.getId(),
                "Paciente " + historia.getPaciente().getCodigo() + ": "
                        + solicitud.codigosCondiciones().size() + " condiciones, "
                        + solicitud.codigosAlergias().size() + " alergias.");
        return mapper.aAntecedentes(historia);
    }

    /**
     * Crea la ficha de evaluacion inicial o la reemplaza si ya existe (una
     * por historia, sin versiones). La firma el especialista autenticado: una
     * cuenta con rol Especialista pero sin perfil (creada desde Usuarios, no
     * desde Especialistas) no puede.
     */
    @Transactional
    public EvaluacionPodologicaDetalle guardarEvaluacionPodologica(
            Long idPaciente, SolicitudGuardarEvaluacionPodologica solicitud) {
        HistoriaClinica historia = obtenerDe(idPaciente);
        Especialista especialista = especialistaActual();

        EvaluacionPodologica evaluacion = evaluaciones.findConDetalleByHistoria_Id(historia.getId())
                .orElseGet(() -> new EvaluacionPodologica(historia, especialista, solicitud.fecha()));
        boolean nueva = evaluacion.getId() == null;

        evaluacion.setEspecialista(especialista);
        evaluacion.setFecha(solicitud.fecha());
        evaluacion.setMotivoConsulta(solicitud.motivoConsulta());
        evaluacion.setCalzadoHabitual(solicitud.calzadoHabitual());
        evaluacion.setActividad(solicitud.actividad());
        evaluacion.setTipoPieDerecho(solicitud.derecho().tipoPie());
        evaluacion.setTipoPieIzquierdo(solicitud.izquierdo().tipoPie());
        evaluacion.setAlteracionOtraDerecho(solicitud.derecho().alteracionOtra());
        evaluacion.setAlteracionOtraIzquierdo(solicitud.izquierdo().alteracionOtra());
        evaluacion.getAlteraciones().clear();
        solicitud.derecho().alteraciones()
                .forEach(alteracion -> evaluacion.getAlteraciones().add(new AlteracionEnPie(Pie.DERECHO, alteracion)));
        solicitud.izquierdo().alteraciones()
                .forEach(alteracion -> evaluacion.getAlteraciones().add(new AlteracionEnPie(Pie.IZQUIERDO, alteracion)));
        evaluacion.setRiesgoPieDiabetico(solicitud.riesgoPieDiabetico());
        evaluacion.setPulsosDerecho(solicitud.derecho().pulsos());
        evaluacion.setPulsosIzquierdo(solicitud.izquierdo().pulsos());
        evaluacion.setSensibilidadDerecho(solicitud.derecho().sensibilidad());
        evaluacion.setSensibilidadIzquierdo(solicitud.izquierdo().sensibilidad());
        evaluacion.setPielUnas(solicitud.pielUnas());
        evaluacion.setMarcha(solicitud.marcha());
        evaluacion.setDiagnosticoInicial(solicitud.diagnosticoInicial());
        evaluacion.setPlanInicial(solicitud.planInicial());

        EvaluacionPodologica guardada = evaluaciones.saveAndFlush(evaluacion);
        auditoria.registrar(
                ACCION_EVALUACION,
                RECURSO,
                historia.getId(),
                (nueva ? "Abierta" : "Actualizada") + " por " + especialista.getNombre()
                        + " para el paciente " + historia.getPaciente().getCodigo() + ".");
        return mapper.aEvaluacion(guardada);
    }

    /** Listas fijas para los formularios (ADR-097). */
    @Transactional(readOnly = true)
    public CatalogoHistoriaClinica catalogo() {
        return new CatalogoHistoriaClinica(
                condiciones.findAllByOrderByOrden().stream()
                        .map(condicion -> new CatalogoItem(condicion.getCodigo(), condicion.getNombre()))
                        .toList(),
                alergias.findAllByOrderByOrden().stream()
                        .map(alergia -> new CatalogoItem(alergia.getCodigo(), alergia.getNombre()))
                        .toList(),
                deEnum(TipoPie.values(), TipoPie::etiqueta),
                deEnum(AlteracionPie.values(), AlteracionPie::etiqueta),
                deEnum(RiesgoPieDiabetico.values(), RiesgoPieDiabetico::etiqueta),
                deEnum(EstadoPulsos.values(), EstadoPulsos::etiqueta),
                deEnum(Sensibilidad.values(), Sensibilidad::etiqueta));
    }

    /**
     * Historia del paciente, para los modulos que cuelgan de ella, como los
     * documentos clinicos (RB-19).
     *
     * <p>Distingue los dos fallos: si el paciente no existe devuelve
     * {@code paciente_no_encontrado}, y solo si existe sin historia devuelve
     * {@code historia_clinica_no_encontrada}.
     */
    @Transactional(readOnly = true)
    public HistoriaClinica obtenerDe(Long idPaciente) {
        HistoriaClinica historia = historias.findConPacienteByPacienteId(idPaciente)
                .orElseThrow(() -> {
                    if (!pacientes.existsById(idPaciente)) {
                        return new PacienteNoEncontradoException(idPaciente);
                    }
                    return new HistoriaClinicaNoEncontradaException(idPaciente);
                });
        // La puerta de la historia, sus documentos, la fisioterapia y las recetas (ADR-127).
        alcance.exigirVisible(historia.getPaciente());
        return historia;
    }

    private static <E extends Enum<E>> List<CatalogoItem> deEnum(E[] valores, Function<E, String> etiqueta) {
        return Arrays.stream(valores).map(valor -> new CatalogoItem(valor.name(), etiqueta.apply(valor))).toList();
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }

    private Especialista especialistaActual() {
        Usuario usuario = usuarioActual();
        return especialistas.findByUsuario_Id(usuario.getId())
                .orElseThrow(() -> new UsuarioSinPerfilDeEspecialistaException(usuario.getIdentificadorAcceso()));
    }
}
