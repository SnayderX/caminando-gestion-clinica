package com.caminando.cita.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.CitaCambio;
import com.caminando.cita.domain.ConfirmacionCita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.mapper.CitaMapper;
import com.caminando.cita.repository.CitaCambioRepository;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.cita.web.AgendaEspecialista;
import com.caminando.cita.web.CitaCambioResumen;
import com.caminando.cita.web.CitaDetalle;
import com.caminando.cita.web.CitaResumen;
import com.caminando.cita.web.PaginaCitas;
import com.caminando.cita.web.ResumenCitasDelDia;
import com.caminando.cita.web.SolicitudAsignarPaciente;
import com.caminando.cita.web.SolicitudConfirmarCita;
import com.caminando.cita.web.SolicitudCorrerCitas;
import com.caminando.cita.web.SolicitudCrearCita;
import com.caminando.cita.web.SolicitudModificarCita;
import com.caminando.cita.web.SolicitudNoAsistio;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.especialista.service.EspecialistaInactivoException;
import com.caminando.especialista.service.ServicioEspecialista;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.paciente.service.PacienteNoEncontradoException;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.service.ProcedimientoNoAplicableException;
import com.caminando.procedimiento.service.ServicioProcedimiento;
import com.caminando.security.AccesoSedeDenegadoException;
import com.caminando.security.ContextoSeguridad;
import com.caminando.security.RolSistema;
import com.caminando.security.UsuarioAutenticado;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.sede.service.ServicioSede;
import com.caminando.config.ClinicaProperties;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones de negocio sobre citas (RF-07 a RF-09; CU-07 a CU-09).
 *
 * <p>Crear, modificar, cancelar y reprogramar son de Recepcion y Administracion
 * (RB-25); la gestion global de la agenda les corresponde a ellos. El
 * Especialista solo consulta sus propias citas mediante su usuario (RB-25,
 * ADR-041); esa restriccion por rol, y el resto de la matriz fija (RF-21,
 * ADR-117), viven en {@link com.caminando.cita.web.CitaController}.
 */
@Service
public class ServicioCita {

    private static final int TAMANO_POR_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;

    /**
     * Una cita con procedimiento previsto de esta especialidad se ve en la
     * agenda de todas las sedes donde trabaja su especialista (reunion del
     * 2026-09-04), aunque pertenezca a una sola (RB-07): la cobra y atiende la
     * sede que la registro. Nombre del catalogo sembrado por V23.
     */
    public static final String ESPECIALIDAD_VISIBLE_EN_TODAS_LAS_SEDES = "Biomecánica";
    private static final Sort ORDEN = Sort.by(Sort.Direction.ASC, "fechaHoraInicio");

    private final CitaRepository citas;
    private final SedeRepository sedes;
    private final EspecialistaRepository especialistasRepo;
    private final PacienteRepository pacientes;
    private final ServicioEspecialista especialistas;
    private final ServicioProcedimiento procedimientos;
    private final CitaMapper mapper;
    private final AlcancePacientes alcancePacientes;
    private final AlcanceCitas alcanceCitas;
    private final ContextoSeguridad contexto;
    private final ClinicaProperties clinica;
    private final CitaCambioRepository cambios;
    private final UsuarioRepository usuarios;
    private final ServicioAuditoria auditoria;

    static final String RECURSO_CITA = "CITA";
    static final String ACCION_INASISTENCIA_DESHECHA = "CITA_INASISTENCIA_DESHECHA";
    static final String ACCION_EN_CONSULTA = "CITA_EN_CONSULTA";
    static final String ACCION_EN_CONSULTA_QUITADA = "CITA_EN_CONSULTA_QUITADA";

    public ServicioCita(
            CitaRepository citas,
            SedeRepository sedes,
            EspecialistaRepository especialistasRepo,
            PacienteRepository pacientes,
            ServicioEspecialista especialistas,
            ServicioProcedimiento procedimientos,
            CitaMapper mapper,
            AlcancePacientes alcancePacientes,
            AlcanceCitas alcanceCitas,
            ContextoSeguridad contexto,
            ClinicaProperties clinica,
            CitaCambioRepository cambios,
            UsuarioRepository usuarios,
            ServicioAuditoria auditoria) {
        this.citas = citas;
        this.sedes = sedes;
        this.especialistasRepo = especialistasRepo;
        this.pacientes = pacientes;
        this.especialistas = especialistas;
        this.procedimientos = procedimientos;
        this.mapper = mapper;
        this.alcancePacientes = alcancePacientes;
        this.alcanceCitas = alcanceCitas;
        this.contexto = contexto;
        this.clinica = clinica;
        this.cambios = cambios;
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    /**
     * Crea una cita en la sede indicada. Sin paciente queda {@code
     * DISPONIBLE} (franja abierta del especialista); con paciente queda
     * {@code PENDIENTE} directamente. Exige acceso a la sede (ADR-026,
     * ADR-055), que el especialista trabaje ahi (RB-05) y que no quede
     * doblemente ocupado (validacion de solapamiento).
     */
    @Transactional
    public CitaDetalle crear(SolicitudCrearCita solicitud) {
        contexto.exigirAccesoASede(solicitud.idSede());
        exigirDiaNoPasado(solicitud.fechaHoraInicio());

        Sede sede = sedes.findById(solicitud.idSede())
                .orElseThrow(() -> new SedeNoEncontradaException(solicitud.idSede()));
        // Una sede desactivada conserva sus citas pero no recibe nuevas (ADR-111).
        ServicioSede.exigirActiva(sede);
        // Sin especialista: «cualquier podologo», la toma quien la atiende (decision del 2026-12-10).
        Especialista especialista = null;
        if (solicitud.idEspecialista() != null) {
            especialista = especialistas.obtenerConDetalle(solicitud.idEspecialista());
            // Puede ser de otra sede: viene de apoyo (decision del 2026-12-14).
            exigirEspecialistaActivo(especialista);
        } else if (solicitud.idPaciente() == null) {
            throw CitaSinEspecialistaException.franjaSinEspecialista();
        }

        Paciente paciente = solicitud.idPaciente() == null ? null : obtenerPaciente(solicitud.idPaciente());
        if (paciente != null) {
            // Una cita aqui pondria al paciente en la agenda de una sede que no debe verlo (ADR-127).
            alcancePacientes.exigirDelGrupoDe(paciente, sede);
        }
        EstadoCita estado = paciente == null ? EstadoCita.DISPONIBLE : EstadoCita.PENDIENTE;

        Instant fin = solicitud.fechaHoraInicio().plusSeconds(solicitud.duracionMinutos() * 60L);
        exigirFueraDeLaMadrugada(solicitud.fechaHoraInicio(), fin);
        if (especialista != null) {
            exigirSinSolapamiento(especialista.getId(), solicitud.fechaHoraInicio(), fin, null, solicitud.aceptaCruce());
        }

        Cita cita = new Cita(
                sede,
                especialista,
                paciente,
                solicitud.fechaHoraInicio(),
                solicitud.duracionMinutos(),
                estado,
                solicitud.motivo());
        cita.setProcedimientoPrevisto(procedimientoPrevisto(solicitud.idProcedimientoPrevisto(), especialista));
        cita.setConfirmacion(confirmacionInicial(estado));
        if (solicitud.pidioAlEspecialista()) {
            if (especialista == null) {
                throw CitaSinEspecialistaException.solicitadoSinEspecialista();
            }
            cita.setEspecialistaSolicitado(true);
        }
        return mapper.aDetalle(citas.save(cita));
    }

    /**
     * El procedimiento previsto (ADR-103) debe estar activo y ser de alguna
     * especialidad del especialista de la cita (RB-27), como en la atencion.
     * Nulo si no se indico. En una cita sin asignar solo se exige que este
     * activo: la especialidad se comprueba al registrar la atencion.
     */
    private Procedimiento procedimientoPrevisto(Long idProcedimiento, Especialista especialista) {
        if (idProcedimiento == null) {
            return null;
        }
        Procedimiento procedimiento = procedimientos.obtener(idProcedimiento);
        if (!procedimiento.isActivo()) {
            throw new ProcedimientoNoAplicableException(procedimiento.getNombre(), "está desactivado");
        }
        if (especialista == null) {
            return procedimiento;
        }
        // RB-27 desde la reunion del 2026-09-04: basta con que compartan una especialidad.
        boolean deSuEspecialidad = procedimiento.esDeAlgunaDe(
                especialista.getEspecialidades().stream().map(e -> e.getId()).collect(Collectors.toSet()));
        if (!deSuEspecialidad) {
            throw new ProcedimientoNoAplicableException(
                    procedimiento.getNombre(), "no es de la especialidad del especialista de la cita");
        }
        return procedimiento;
    }

    /**
     * Citas del paciente, de cualquier sede de su grupo (RB-06, RB-23,
     * ADR-127). Un paciente de un grupo que el usuario no ve responde como
     * inexistente, igual que su detalle y su historia clinica.
     */
    @Transactional(readOnly = true)
    public PaginaCitas buscarPorPaciente(Long idPaciente, Integer pagina, Integer tamano) {
        pacientes.findById(idPaciente).ifPresent(alcancePacientes::exigirVisible);
        return mapper.aPagina(
                citas.findByPaciente_IdOrderByFechaHoraInicioDesc(idPaciente, paginacion(pagina, tamano)));
    }

    /** Agenda de una sede, con los filtros opcionales de busqueda (RB-07, RB-25). */
    @Transactional(readOnly = true)
    public PaginaCitas buscarPorSede(
            Long idSede,
            Long idEspecialista,
            Long idPaciente,
            EstadoCita estado,
            Instant desde,
            Instant hasta,
            Integer pagina,
            Integer tamano) {
        contexto.exigirAccesoASede(idSede);
        Page<Cita> resultados = citas.buscarPorSede(
                idSede,
                ESPECIALIDAD_VISIBLE_EN_TODAS_LAS_SEDES,
                idEspecialista,
                idPaciente,
                estado,
                desde,
                hasta,
                paginacion(pagina, tamano));
        return mapper.aPagina(resultados);
    }

    /**
     * Citas propias del especialista vinculado al usuario autenticado (RB-25,
     * ADR-041). Si el usuario no tiene un especialista vinculado, devuelve una
     * pagina vacia: no es un error, simplemente no tiene agenda propia.
     */
    @Transactional(readOnly = true)
    public PaginaCitas buscarPropias(Instant desde, Instant hasta, Integer pagina, Integer tamano) {
        Long idUsuario = contexto.exigirUsuarioActual().id();
        return especialistasRepo.findByUsuario_Id(idUsuario)
                .map(especialista -> mapper.aPagina(
                        citas.buscarPorEspecialista(especialista.getId(), desde, hasta, paginacion(pagina, tamano))))
                .orElseGet(() -> mapper.aPagina(Page.empty(paginacion(pagina, tamano))));
    }

    /**
     * Agenda de un especialista en un rango, en todas sus sedes (RB-05), para
     * reprogramarle una cita sin agendarle encima en otra sede (reunion con el
     * cliente del 2026-09-04). Solo puede pedirla quien comparte alguna sede
     * con el (o el Administrador, ADR-055); de las sedes a las que no tiene
     * acceso recibe la ocupacion sin paciente ni motivo (RB-04).
     */
    @Transactional(readOnly = true)
    public AgendaEspecialista agendaDelEspecialista(Long idEspecialista, Instant desde, Instant hasta) {
        Especialista especialista = especialistas.obtenerConDetalle(idEspecialista);
        List<Long> idsSedes = especialista.getSedes().stream().map(Sede::getId).toList();
        if (idsSedes.stream().noneMatch(contexto::puedeOperarEnSede)) {
            throw new AccesoSedeDenegadoException(idsSedes.isEmpty() ? null : idsSedes.getFirst());
        }
        return mapper.aAgendaEspecialista(
                especialista,
                citas.listarPorEspecialistaEntre(idEspecialista, desde, hasta),
                contexto::puedeOperarEnSede);
    }

    /**
     * Recuento de citas de hoy por estado (RB-09). Con {@code idSede}, de esa
     * sede unicamente (validando el alcance, RB-04/ADR-055) -- para Inicio,
     * donde las cifras acompanan al resto del panel filtrado por sede. Sin
     * ella, combinado entre todas las sedes del usuario autenticado -- todas
     * si es Administrador, que no figura en {@code usuario_sede} (ADR-055).
     * En ambos casos se calcula sobre todas las citas del dia, no sobre una
     * pagina ya cargada.
     */
    @Transactional(readOnly = true)
    public ResumenCitasDelDia resumenDelDia(Long idSede, Instant desde, Instant hasta) {
        List<Long> idsSedes;
        if (idSede != null) {
            contexto.exigirAccesoASede(idSede);
            idsSedes = List.of(idSede);
        } else {
            UsuarioAutenticado usuario = contexto.exigirUsuarioActual();
            idsSedes = usuario.esAdministrador()
                    ? sedes.findAll().stream().map(Sede::getId).toList()
                    : List.copyOf(usuario.idsSedes());
        }
        if (idsSedes.isEmpty()) {
            return mapper.aResumenDelDia(List.of());
        }
        return mapper.aResumenDelDia(citas.resumenPorSedes(idsSedes, desde, hasta));
    }

    /**
     * Igual que {@link #resumenDelDia}, pero de las citas propias del
     * especialista vinculado al usuario autenticado (RB-25, ADR-041). Si no
     * tiene ninguno vinculado, no es un error: simplemente no tiene agenda
     * propia que resumir.
     */
    @Transactional(readOnly = true)
    public ResumenCitasDelDia resumenPropioDelDia(Instant desde, Instant hasta) {
        Long idUsuario = contexto.exigirUsuarioActual().id();
        return especialistasRepo.findByUsuario_Id(idUsuario)
                .map(especialista -> mapper.aResumenDelDia(citas.resumenPorEspecialista(especialista.getId(), desde, hasta)))
                .orElseGet(() -> mapper.aResumenDelDia(List.of()));
    }

    @Transactional(readOnly = true)
    public CitaDetalle consultar(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirConsultable(cita);
        return mapper.aDetalle(cita);
    }

    /**
     * Modifica o reprograma una cita (RF-09; CU-08): especialista, fecha, hora
     * y duracion. Solo se admite mientras esta {@code DISPONIBLE} o {@code
     * PENDIENTE} (RB-10); vuelve a validar que el especialista este activo y el
     * solapamiento. El cambio queda en el historial de la cita con su motivo
     * (ADR-124).
     */
    @Transactional
    public CitaDetalle modificar(Long id, SolicitudModificarCita solicitud) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        exigirEstadoModificable(cita, "modificar/reprogramar");
        exigirDiaNoPasado(solicitud.fechaHoraInicio());

        // Sin especialista: vuelve a «cualquier podologo» (pedido de la clinica
        // del 2026-12-15), como al crearla; solo una cita con paciente.
        Especialista especialista = null;
        if (solicitud.idEspecialista() != null) {
            especialista = especialistas.obtenerConDetalle(solicitud.idEspecialista());
            // Puede ser de otra sede: viene de apoyo (decision del 2026-12-14).
            exigirEspecialistaActivo(especialista);
        } else if (cita.getPaciente() == null) {
            throw CitaSinEspecialistaException.franjaSinEspecialista();
        } else if (Boolean.TRUE.equals(solicitud.especialistaSolicitado())) {
            throw CitaSinEspecialistaException.solicitadoSinEspecialista();
        }

        Instant fin = solicitud.fechaHoraInicio().plusSeconds(solicitud.duracionMinutos() * 60L);
        exigirFueraDeLaMadrugada(solicitud.fechaHoraInicio(), fin);
        if (especialista != null) {
            exigirSinSolapamiento(especialista.getId(), solicitud.fechaHoraInicio(), fin, cita.getId(), solicitud.aceptaCruce());
        }

        CitaCambio cambio = new CitaCambio(cita, solicitud.motivoCambio(), usuarioActual(), Instant.now());
        cita.setEspecialista(especialista);
        if (especialista == null) {
            cita.setEspecialistaSolicitado(false);
        } else if (solicitud.especialistaSolicitado() != null) {
            cita.setEspecialistaSolicitado(solicitud.especialistaSolicitado());
        }
        boolean cambiaLaHora = !cita.getFechaHoraInicio().equals(solicitud.fechaHoraInicio());
        cita.fijarInicio(solicitud.fechaHoraInicio(), solicitud.duracionMinutos());
        cita.setProcedimientoPrevisto(procedimientoPrevisto(solicitud.idProcedimientoPrevisto(), especialista));
        if (cambiaLaHora) {
            // Lo confirmado era otra fecha: la confirmacion vuelve a nacer con la regla del alta.
            cita.setConfirmacion(confirmacionInicial(cita.getEstado()));
            // Y la consulta marcada era la del momento anterior.
            cita.setEnConsultaDesde(null);
        }
        // A la misma hora (otro especialista, otra duracion) el paciente ya
        // confirmo ese momento: la confirmacion se queda (queja de la clinica
        // del 2026-12-16), y tambien la consulta si ya estaba dentro.
        cambio.registrarDespues();
        cambios.save(cambio);
        return mapper.aDetalle(cita);
    }

    /**
     * Corrige quien atendio una cita {@code ATENDIDO} (pedido de la clinica
     * del 2026-12-16): a veces se registra la atencion con el especialista
     * equivocado. Lo hacen Recepcion y Administracion (el controlador), sin
     * motivo; Recepcion solo el mismo dia y los dias pasados Administracion
     * (RB-35), como al reprogramar. Tambien si ya se cobro: el cobro no
     * depende de quien atendio. Que los procedimientos registrados sean de su
     * especialidad lo comprueba la atencion, en la misma transaccion. Queda
     * en el historial de la cita.
     */
    @Transactional
    public CitaDetalle corregirQuienAtendio(Long id, Long idEspecialista, boolean aceptaCruce) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        if (cita.getEstado() != EstadoCita.ATENDIDO) {
            throw new EstadoCitaInvalidoException(cita.getId(), cita.getEstado(), "corregir quién la atendió");
        }
        exigirDiaNoPasado(cita.getFechaHoraInicio());
        Especialista especialista = especialistas.obtenerConDetalle(idEspecialista);
        if (cita.getEspecialista() != null && cita.getEspecialista().getId().equals(especialista.getId())) {
            return mapper.aDetalle(cita);
        }
        // Puede ser de otra sede: viene de apoyo (decision del 2026-12-14).
        exigirEspecialistaActivo(especialista);
        exigirSinSolapamiento(
                especialista.getId(), cita.getFechaHoraInicio(), cita.getFechaHoraFin(), cita.getId(), aceptaCruce);

        CitaCambio cambio = new CitaCambio(cita, "Corrección de quién la atendió.", usuarioActual(), Instant.now());
        cita.setEspecialista(especialista);
        cita.setEspecialistaSolicitado(false);
        cambio.registrarDespues();
        cambios.save(cambio);
        return mapper.aDetalle(cita);
    }

    /**
     * Corre un bloque de citas (reunion con el cliente del 2026-10-08,
     * ADR-124): las Disponibles y Pendientes del especialista en la sede que
     * empiezan desde {@code desde} hasta el final de ese dia se mueven los
     * minutos indicados, cada una con su entrada en el historial. Todas o
     * ninguna: si alguna chocaria con una cita que no se mueve, no se corre
     * ninguna. La confirmacion renace como al reprogramar.
     */
    @Transactional
    public List<CitaResumen> correr(SolicitudCorrerCitas solicitud) {
        contexto.exigirAccesoASede(solicitud.idSede());
        Especialista especialista = especialistas.obtenerConDetalle(solicitud.idEspecialista());
        // Tambien el de apoyo de otra sede, que tiene su columna el dia que atiende aqui.
        exigirEspecialistaActivo(especialista);

        LocalDate dia = solicitud.desde().atZone(clinica.zona()).toLocalDate();
        Instant finDelDia = dia.plusDays(1).atStartOfDay(clinica.zona()).toInstant();
        List<Cita> bloque = citas.listarBloque(solicitud.idSede(), especialista.getId(), solicitud.desde(), finDelDia);
        if (bloque.isEmpty()) {
            return List.of();
        }

        // Primero se comprueba todo y solo despues se mueve: todas o ninguna.
        long segundos = solicitud.minutos() * 60L;
        bloque.forEach(cita -> {
            exigirDiaNoPasado(cita.getFechaHoraInicio().plusSeconds(segundos));
            exigirFueraDeLaMadrugada(
                    cita.getFechaHoraInicio().plusSeconds(segundos), cita.getFechaHoraFin().plusSeconds(segundos));
        });
        Instant ahora = Instant.now();
        List<Long> ids = bloque.stream().map(Cita::getId).toList();
        DateTimeFormatter hora = DateTimeFormatter.ofPattern("HH:mm").withZone(clinica.zona());
        String chocan = bloque.stream()
                .filter(cita -> citas.existeSolapadaFueraDe(
                        especialista.getId(),
                        cita.getFechaHoraInicio().plusSeconds(segundos),
                        cita.getFechaHoraFin().plusSeconds(segundos),
                        ids,
                        ahora))
                .map(cita -> hora.format(cita.getFechaHoraInicio()))
                .collect(Collectors.joining(", "));
        if (!chocan.isEmpty() && !solicitud.aceptaCruce()) {
            throw new CitasDelBloqueSuperpuestasException(chocan);
        }

        Usuario usuario = usuarioActual();
        for (Cita cita : bloque) {
            Instant nuevoInicio = cita.getFechaHoraInicio().plusSeconds(segundos);
            CitaCambio cambio = new CitaCambio(cita, solicitud.motivo(), usuario, ahora);
            cita.fijarInicio(nuevoInicio, cita.getDuracionMinutos());
            cita.setConfirmacion(confirmacionInicial(cita.getEstado()));
            cambio.registrarDespues();
            cambios.save(cambio);
        }
        return mapper.aResumenes(bloque);
    }

    /**
     * Historial de cambios de la cita, el mas reciente primero (ADR-124). Los
     * motivos son de la sede de la cita: el Especialista lo ve en sus citas y
     * el resto, en las que salen en la agenda de sus sedes (RB-04, ADR-123),
     * incluida la de Biomecanica de otra sede que se dibuja en ella.
     */
    @Transactional(readOnly = true)
    public List<CitaCambioResumen> historial(Long id) {
        Cita cita = obtenerObligatoria(id);
        boolean esEspecialista = contexto.exigirUsuarioActual().roles().contains(RolSistema.ESPECIALISTA.nombre());
        if (esEspecialista || !estaEnSuAgenda(cita)) {
            exigirSuyaOEnSuSede(cita, "Solo el especialista de la cita puede ver su historial.");
        }
        return cambios.findByCita_IdOrderByRealizadoEnDescIdDesc(id).stream()
                .map(CitaCambioResumen::desde)
                .toList();
    }

    /** Asigna un paciente a una cita {@code DISPONIBLE}, que pasa a {@code PENDIENTE}. */
    @Transactional
    public CitaDetalle asignarPaciente(Long id, SolicitudAsignarPaciente solicitud) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        exigirEstado(cita, EstadoCita.DISPONIBLE, "asignar paciente");

        Paciente paciente = obtenerPaciente(solicitud.idPaciente());
        alcancePacientes.exigirDelGrupoDe(paciente, cita.getSede());
        cita.setPaciente(paciente);
        cita.setEstado(EstadoCita.PENDIENTE);
        // Recien ahora hay a quien llamar: la confirmacion nace aqui, con la misma regla del alta.
        cita.setConfirmacion(confirmacionInicial(EstadoCita.PENDIENTE));
        return mapper.aDetalle(cita);
    }

    /**
     * Resultado de la llamada al paciente (reunion con el cliente del
     * 2026-09-04): confirmada o no confirmada, a mano, por Recepcion o
     * Administracion. Sobre cualquier cita Pendiente (decision del
     * 2026-12-14), tambien las que nacieron sin confirmacion antes de esa
     * fecha; la confirmacion informa y no cambia el estado de RB-09.
     */
    @Transactional
    public CitaDetalle registrarConfirmacion(Long id, SolicitudConfirmarCita solicitud) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        if (cita.getEstado() != EstadoCita.PENDIENTE
                || solicitud.confirmacion() == ConfirmacionCita.PENDIENTE_CONFIRMACION) {
            throw new ConfirmacionNoAplicableException(id);
        }
        cita.setConfirmacion(solicitud.confirmacion());
        return mapper.aDetalle(cita);
    }

    /**
     * Confirmacion con la que nace (o renace, al reprogramar) una cita: toda
     * cita Pendiente nace por confirmar, sea cual sea su fecha (decision del
     * 2026-12-14; antes, solo las de mas de 7 dias de anticipacion). Una
     * franja Disponible no tiene a quien llamar.
     */
    private ConfirmacionCita confirmacionInicial(EstadoCita estado) {
        return estado == EstadoCita.PENDIENTE ? ConfirmacionCita.PENDIENTE_CONFIRMACION : null;
    }

    /** Cancela una cita que todavia no se atendio (RB-10). */
    @Transactional
    public CitaDetalle cancelar(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        exigirEstadoModificable(cita, "cancelar");

        cita.setEstado(EstadoCita.CANCELADO);
        return mapper.aDetalle(cita);
    }

    /** Registra la inasistencia de una cita {@code PENDIENTE} (RF-12; CU-11, RB-11, RB-12). */
    @Transactional
    public CitaDetalle marcarNoAsistio(Long id, SolicitudNoAsistio solicitud) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        exigirEstado(cita, EstadoCita.PENDIENTE, "registrar la inasistencia");

        cita.setEstado(EstadoCita.NO_ASISTIO);
        cita.setObservacionInasistencia(solicitud.observacion());
        cita.setEnConsultaDesde(null);
        return mapper.aDetalle(cita);
    }

    /**
     * «En consulta» manual (pedido de la clinica del 2026-12-14): ya no se
     * deduce de la hora ni de la confirmacion. Lo marcan Recepcion, Jefe de
     * area y Administracion en la sede de la cita, o el especialista en las
     * suyas, el dia de la cita a cualquier hora (el paciente pudo pasar antes).
     * Dura hasta registrar la atencion, que deja la cita en Atendido.
     */
    @Transactional
    public CitaDetalle pasarAConsulta(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirSuyaOEnSuSede(cita, "Solo el especialista de la cita puede pasarla a consulta.");
        exigirEstado(cita, EstadoCita.PENDIENTE, "pasar a consulta");
        LocalDate dia = cita.getFechaHoraInicio().atZone(clinica.zona()).toLocalDate();
        if (!dia.equals(LocalDate.now(clinica.zona()))) {
            throw new ConsultaFueraDeSuDiaException();
        }
        if (cita.getEnConsultaDesde() == null) {
            cita.setEnConsultaDesde(Instant.now().truncatedTo(ChronoUnit.MINUTES));
            auditoria.registrar(ACCION_EN_CONSULTA, RECURSO_CITA, cita.getId(), "Pasa a consulta.");
        }
        return mapper.aDetalle(cita);
    }

    /** Quita un «En consulta» puesto por error: la cita sigue Pendiente. Los mismos que lo marcan. */
    @Transactional
    public CitaDetalle quitarDeConsulta(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirSuyaOEnSuSede(cita, "Solo el especialista de la cita puede quitarla de consulta.");
        exigirEstado(cita, EstadoCita.PENDIENTE, "quitar de consulta");
        if (cita.getEnConsultaDesde() != null) {
            cita.setEnConsultaDesde(null);
            auditoria.registrar(ACCION_EN_CONSULTA_QUITADA, RECURSO_CITA, cita.getId(), "Deja de estar en consulta.");
        }
        return mapper.aDetalle(cita);
    }

    /**
     * Deshace un «No asistio» marcado por error (decision del 2026-12-14): la
     * cita vuelve a {@code PENDIENTE} y desde ahi se registra la atencion como
     * siempre. Lo hacen Recepcion, Jefe de area y Administracion en la sede de
     * la cita, el mismo dia de la cita o antes (una cita proxima marcada por
     * error, pedido del 2026-12-14); de un dia anterior a hoy, en la hora de la
     * clinica, la inasistencia queda fija. Queda en la auditoria con quien lo
     * deshizo y la observacion que se pierde.
     */
    @Transactional
    public CitaDetalle deshacerNoAsistio(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirAccesoASedeDeLaCita(cita);
        exigirEstado(cita, EstadoCita.NO_ASISTIO, "deshacer la inasistencia");
        LocalDate dia = cita.getFechaHoraInicio().atZone(clinica.zona()).toLocalDate();
        if (dia.isBefore(LocalDate.now(clinica.zona()))) {
            throw new InasistenciaFueraDePlazoException();
        }
        // Al quedar libre su franja, otra cita pudo ocupar el sitio: volver a
        // Pendiente no puede dejar al especialista con dos citas a la vez.
        if (cita.getEspecialista() != null) {
            exigirSinSolapamiento(
                    cita.getEspecialista().getId(), cita.getFechaHoraInicio(), cita.getFechaHoraFin(), cita.getId(), false);
        }

        String observacion = cita.getObservacionInasistencia();
        cita.setEstado(EstadoCita.PENDIENTE);
        cita.setObservacionInasistencia(null);
        auditoria.registrar(
                ACCION_INASISTENCIA_DESHECHA,
                RECURSO_CITA,
                cita.getId(),
                observacion == null || observacion.isBlank()
                        ? "Vuelve a Pendiente."
                        : "Vuelve a Pendiente. Observación de la inasistencia: " + observacion);
        return mapper.aDetalle(cita);
    }

    /**
     * «Terminar ahora» (reunion con el cliente del 2026-10-08, ADR-122): la
     * atencion acabo antes de lo previsto y el resto de la franja queda libre
     * para otra cita. El fin pasa al minuto actual; la duracion se recalcula.
     *
     * <p>Solo una cita Pendiente o Atendida que este en curso (ya empezo y no
     * acabo). La terminan Recepcion y Administracion de la sede de la cita, y
     * el Especialista solo las suyas.
     */
    @Transactional
    public CitaDetalle terminar(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirSuyaOEnSuSede(cita, "Solo el especialista de la cita puede terminarla.");
        if (cita.getEstado() != EstadoCita.PENDIENTE && cita.getEstado() != EstadoCita.ATENDIDO) {
            throw new EstadoCitaInvalidoException(cita.getId(), cita.getEstado(), "terminar antes");
        }

        Instant ahora = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        if (!ahora.isAfter(cita.getFechaHoraInicio()) || !ahora.isBefore(cita.getFechaHoraFin())) {
            throw new CitaNoEnCursoException(cita.getId());
        }
        int duracion = (int) Duration.between(cita.getFechaHoraInicio(), ahora).toMinutes();
        cita.fijarInicio(cita.getFechaHoraInicio(), duracion);
        return mapper.aDetalle(cita);
    }

    /**
     * Transiciona una cita {@code PENDIENTE} a {@code ATENDIDO}. La invoca
     * {@code ServicioAtencion} al registrar la atencion (ADR-037): la cita y su
     * atencion se guardan en la misma transaccion.
     *
     * <p>Recepcion y Administracion, en las citas de sus sedes (RB-04). El
     * Especialista, solo en las suyas (RB-25, ADR-041) o en una sin asignar
     * de una sede donde trabaja, que entonces toma: que la interfaz solo le
     * muestre sus citas no basta, porque la API se puede llamar a mano.
     */
    @Transactional
    public Cita marcarAtendido(Long id) {
        Cita cita = obtenerObligatoria(id);
        exigirSuyaOEnSuSede(cita, "Solo el especialista de la cita puede registrar su atención.");
        exigirEstado(cita, EstadoCita.PENDIENTE, "registrar la atencion");
        if (cita.estaSinAsignar()) {
            tomarSinAsignar(cita);
        }
        cita.setEstado(EstadoCita.ATENDIDO);
        terminarSiEstaEnCurso(cita);
        return cita;
    }

    /**
     * Una cita sin asignar la toma el especialista que registra su atencion
     * (decision del 2026-12-10): el podologo que quedo libre. Debe trabajar
     * en la sede de la cita. Recepcion o Administracion no pueden registrarla
     * sin antes asignarle quien la atendio. Queda en el historial de cambios.
     */
    private void tomarSinAsignar(Cita cita) {
        Long idUsuario = contexto.exigirUsuarioActual().id();
        Especialista especialista = especialistasRepo.findByUsuario_Id(idUsuario)
                .orElseThrow(CitaSinEspecialistaException::atencionSinEspecialista);
        especialista = especialistas.obtenerConDetalle(especialista.getId());
        exigirEspecialistaActivo(especialista);
        exigirEspecialistaEnSede(especialista, cita.getSede().getId());
        CitaCambio cambio = new CitaCambio(
                cita, "La tomó al registrar la atención.", usuarioActual(), Instant.now());
        cita.setEspecialista(especialista);
        cambio.registrarDespues();
        cambios.save(cambio);
    }

    /**
     * Registrar la atencion termina la cita (decision del 2026-12-10, sobre
     * ADR-122): si la cita va de 10:00 a 11:00 y la atencion se registra a las
     * 10:34, la cita queda de 10:00 a 10:34 y el especialista libre desde ahi.
     * Fuera de su franja (antes de empezar o despues del fin previsto) no se
     * toca: alargarla podria pisar la cita siguiente.
     */
    private void terminarSiEstaEnCurso(Cita cita) {
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        if (ahora.isAfter(cita.getFechaHoraInicio()) && ahora.isBefore(cita.getFechaHoraFin())) {
            int duracion = (int) Duration.between(cita.getFechaHoraInicio(), ahora).toMinutes();
            cita.fijarInicio(cita.getFechaHoraInicio(), duracion);
        }
    }

    /**
     * Cita con sus asociaciones cargadas, para que otros modulos (Atencion) la
     * usen. La de un paciente que el usuario no ve no existe (ADR-127).
     */
    @Transactional(readOnly = true)
    public Cita obtenerObligatoria(Long id) {
        return alcanceCitas.exigirVisible(
                citas.findConDetalleById(id).orElseThrow(() -> new CitaNoEncontradaException(id)));
    }

    private Usuario usuarioActual() {
        return usuarios.getReferenceById(contexto.exigirUsuarioActual().id());
    }

    private Paciente obtenerPaciente(Long id) {
        return alcancePacientes.exigirVisible(
                pacientes.findById(id).orElseThrow(() -> new PacienteNoEncontradoException(id)));
    }

    /**
     * Ni crear ni reprogramar en un dia anterior a hoy, en la hora de la
     * clinica (RB-35). El mismo dia vale a cualquier hora: una cita que no
     * se registro a tiempo se registra despues. El Administrador puede
     * regularizar un dia pasado, y el Jefe de area en su sede (ADR-123).
     */
    /**
     * Rechaza la cita que pisa, aunque sea en parte, de 00:00 a 06:00 de su
     * dia o del siguiente (decision del 2026-12-15).
     */
    private void exigirFueraDeLaMadrugada(Instant inicio, Instant fin) {
        LocalDate dia = inicio.atZone(clinica.zona()).toLocalDate();
        for (LocalDate cada : List.of(dia, dia.plusDays(1))) {
            Instant desde = cada.atStartOfDay(clinica.zona()).toInstant();
            Instant hasta = cada.atTime(6, 0).atZone(clinica.zona()).toInstant();
            if (inicio.isBefore(hasta) && fin.isAfter(desde)) {
                throw new CitaEnLaMadrugadaException();
            }
        }
    }

    private void exigirDiaNoPasado(Instant inicio) {
        if (contexto.exigirUsuarioActual().esAdministracion()) {
            return;
        }
        LocalDate dia = inicio.atZone(clinica.zona()).toLocalDate();
        if (dia.isBefore(LocalDate.now(clinica.zona()))) {
            throw new CitaEnElPasadoException();
        }
    }

    /** El Especialista, solo en sus citas (RB-25, ADR-041); el resto, en las de sus sedes (RB-04). */
    private void exigirSuyaOEnSuSede(Cita cita, String mensajeDenegado) {
        UsuarioAutenticado usuario = contexto.exigirUsuarioActual();
        if (usuario.roles().contains(RolSistema.ESPECIALISTA.nombre())) {
            if (!esDelEspecialistaActual(cita)) {
                throw new AccessDeniedException(mensajeDenegado);
            }
        } else {
            exigirAccesoASedeDeLaCita(cita);
        }
    }

    /**
     * El detalle de una cita se abre desde donde el usuario la ve. La de un
     * paciente ya paso el filtro de grupos (ADR-127) y la ve en la ficha de
     * ese paciente, aunque sea de otra sede del grupo. La que no tiene
     * paciente solo se ve en una agenda: la de su sede, la del especialista
     * de la cita o, si es de Biomecanica, la de las sedes donde trabaja su
     * especialista (reunion del 2026-09-04).
     */
    private void exigirConsultable(Cita cita) {
        if (cita.getPaciente() != null || esDelEspecialistaActual(cita) || estaEnSuAgenda(cita)) {
            return;
        }
        exigirAccesoASedeDeLaCita(cita);
    }

    /** La cita sale en la agenda de alguna sede del usuario (la misma regla que {@code buscarPorSede}). */
    private boolean estaEnSuAgenda(Cita cita) {
        if (contexto.puedeOperarEnSede(cita.getSede().getId())) {
            return true;
        }
        boolean deBiomecanica = cita.getProcedimientoPrevisto() != null
                && cita.getProcedimientoPrevisto().getEspecialidades().stream()
                        .anyMatch(especialidad -> ESPECIALIDAD_VISIBLE_EN_TODAS_LAS_SEDES.equals(especialidad.getNombre()));
        return deBiomecanica && !cita.estaSinAsignar() && cita.getEspecialista().getSedes().stream()
                .anyMatch(sede -> contexto.puedeOperarEnSede(sede.getId()));
    }

    /**
     * La cita es del especialista del usuario o, si esta sin asignar, es de
     * una sede donde trabaja: cualquiera de sus podologos puede tomarla
     * (decision del 2026-12-10).
     */
    private boolean esDelEspecialistaActual(Cita cita) {
        UsuarioAutenticado usuario = contexto.exigirUsuarioActual();
        if (!usuario.roles().contains(RolSistema.ESPECIALISTA.nombre())) {
            return false;
        }
        return especialistasRepo.findByUsuario_Id(usuario.id())
                .map(especialista -> cita.estaSinAsignar()
                        ? especialistas.obtenerConDetalle(especialista.getId()).getSedes().stream()
                                .anyMatch(sede -> sede.getId().equals(cita.getSede().getId()))
                        : especialista.getId().equals(cita.getEspecialista().getId()))
                .orElse(false);
    }

    private void exigirAccesoASedeDeLaCita(Cita cita) {
        contexto.exigirAccesoASede(cita.getSede().getId());
    }

    /** Desactivar la cuenta es la baja del especialista (ADR-090, ADR-094): conserva sus citas, no recibe nuevas. */
    private void exigirEspecialistaActivo(Especialista especialista) {
        if (!especialista.getUsuario().isActivo()) {
            throw new EspecialistaInactivoException(especialista.getId());
        }
    }

    /**
     * Solo al tomar una cita sin asignar desde su propio usuario. Al agendar,
     * reprogramar o correr citas, Recepcion puede elegir un especialista de
     * otra sede que viene de apoyo (decision del 2026-12-14).
     */
    private void exigirEspecialistaEnSede(Especialista especialista, Long idSede) {
        boolean pertenece = especialista.getSedes().stream()
                .anyMatch(sede -> sede.getId().equals(idSede));
        if (!pertenece) {
            throw new EspecialistaNoPerteneceASedeException(especialista.getId(), idSede);
        }
    }

    /**
     * Rechaza el cruce con otra cita del especialista que ocupa su franja
     * (ADR-121), salvo que Recepcion lo haya confirmado ({@code aceptaCruce},
     * pedido de la clinica del 2026-12-15): entonces se registra y la agenda
     * lo pinta en rojo.
     */
    private void exigirSinSolapamiento(
            Long idEspecialista, Instant inicio, Instant fin, Long idExcluida, boolean aceptaCruce) {
        if (aceptaCruce) {
            return;
        }
        if (citas.existeSolapada(idEspecialista, inicio, fin, idExcluida, Instant.now())) {
            throw new CitaSuperpuestaException(idEspecialista);
        }
    }

    private void exigirEstado(Cita cita, EstadoCita esperado, String operacion) {
        if (cita.getEstado() != esperado) {
            throw new EstadoCitaInvalidoException(cita.getId(), cita.getEstado(), operacion);
        }
    }

    /** DISPONIBLE o PENDIENTE: los dos estados desde los que se puede modificar o cancelar (RB-10). */
    private void exigirEstadoModificable(Cita cita, String operacion) {
        if (cita.getEstado() != EstadoCita.DISPONIBLE && cita.getEstado() != EstadoCita.PENDIENTE) {
            throw new EstadoCitaInvalidoException(cita.getId(), cita.getEstado(), operacion);
        }
    }

    private static Pageable paginacion(Integer pagina, Integer tamano) {
        int numero = pagina == null || pagina < 0 ? 0 : pagina;
        int elementos = tamano == null || tamano < 1 ? TAMANO_POR_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
        return PageRequest.of(numero, elementos, ORDEN);
    }
}
