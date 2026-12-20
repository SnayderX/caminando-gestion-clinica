package com.caminando.paquete.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.domain.ProcedimientoRealizado;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.config.ClinicaProperties;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.paciente.service.PacienteNoEncontradoException;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.TipoPago;
import com.caminando.pago.service.ServicioPagos;
import com.caminando.pago.web.PagoDetalle;
import com.caminando.paquete.domain.CuotaPaquete;
import com.caminando.paquete.domain.EstadoPaquete;
import com.caminando.paquete.domain.Paquete;
import com.caminando.paquete.domain.PaquetePaciente;
import com.caminando.paquete.domain.ProcedimientoDelPaquete;
import com.caminando.paquete.repository.CuotaPaqueteRepository;
import com.caminando.paquete.repository.PaquetePacienteRepository;
import com.caminando.paquete.repository.PaqueteRepository;
import com.caminando.paquete.web.CuotaDetalle;
import com.caminando.paquete.web.EstadoCuota;
import com.caminando.paquete.web.PaqueteDetalle;
import com.caminando.paquete.web.PaquetePacienteDetalle;
import com.caminando.paquete.web.ProcedimientoDelPaqueteDetalle;
import com.caminando.paquete.web.SesionPaquete;
import com.caminando.paquete.web.SolicitudAsignarPaquete;
import com.caminando.paquete.web.SolicitudGuardarPaquete;
import com.caminando.paquete.web.SolicitudPagarCuota;
import com.caminando.parametro.service.ServicioParametros;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.service.ServicioProcedimiento;
import com.caminando.security.ContextoSeguridad;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.sede.service.ServicioSede;
import com.caminando.sede.web.SedeResumen;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Paquetes de procedimientos en cuotas (reunion con el cliente del 2026-10-08,
 * ADR-125).
 *
 * <p>El catalogo lo gestiona el Administrador. Recepcion, el Jefe de area y el
 * Administrador asignan un paquete a un paciente en una de sus sedes, que es
 * la que cobra sus cuotas (tipo {@code CUOTA}, con metodo, descuento y
 * anulacion como cualquier pago, ADR-114) y la que lo abandona. Las sesiones
 * se usan en cualquier sede: la atencion con el procedimiento del paquete
 * consume una sola, del paquete activo mas antiguo, y ese procedimiento no
 * suma al importe de la cita. Una cuota vencida solo avisa.
 *
 * <p>Las reglas por rol viven en los controladores; el alcance por sede, aqui.
 */
@Service
public class ServicioPaquetes {

    static final String RECURSO_PAQUETE = "PAQUETE_PACIENTE";
    static final String ACCION_ASIGNADO = "PAQUETE_ASIGNADO";
    static final String ACCION_ABANDONADO = "PAQUETE_ABANDONADO";
    static final String RECURSO_CATALOGO = "PAQUETE";
    static final String ACCION_CATALOGO_GUARDADO = "PAQUETE_CATALOGO_GUARDADO";

    private final PaqueteRepository catalogo;
    private final PaquetePacienteRepository paquetes;
    private final CuotaPaqueteRepository cuotas;
    private final PacienteRepository pacientes;
    private final SedeRepository sedes;
    private final UsuarioRepository usuarios;
    private final ServicioProcedimiento procedimientos;
    private final ServicioPagos pagos;
    private final ServicioParametros parametros;
    private final ServicioAuditoria auditoria;
    private final ContextoSeguridad contexto;
    private final AlcancePacientes alcance;
    private final ClinicaProperties clinica;

    public ServicioPaquetes(
            PaqueteRepository catalogo,
            PaquetePacienteRepository paquetes,
            CuotaPaqueteRepository cuotas,
            PacienteRepository pacientes,
            SedeRepository sedes,
            UsuarioRepository usuarios,
            ServicioProcedimiento procedimientos,
            ServicioPagos pagos,
            ServicioParametros parametros,
            ServicioAuditoria auditoria,
            ContextoSeguridad contexto,
            AlcancePacientes alcance,
            ClinicaProperties clinica) {
        this.catalogo = catalogo;
        this.paquetes = paquetes;
        this.cuotas = cuotas;
        this.pacientes = pacientes;
        this.sedes = sedes;
        this.usuarios = usuarios;
        this.procedimientos = procedimientos;
        this.pagos = pagos;
        this.parametros = parametros;
        this.auditoria = auditoria;
        this.contexto = contexto;
        this.alcance = alcance;
        this.clinica = clinica;
    }

    // --- Catalogo ------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<PaqueteDetalle> listarCatalogo() {
        return catalogo.listarPorNombre().stream().map(PaqueteDetalle::desde).toList();
    }

    @Transactional
    public PaqueteDetalle crear(SolicitudGuardarPaquete solicitud) {
        if (catalogo.existsByNombreIgnoreCase(solicitud.nombre())) {
            throw new PaqueteDuplicadoException(solicitud.nombre());
        }
        Paquete paquete = catalogo.save(new Paquete(
                solicitud.nombre(),
                incluidos(solicitud),
                escala(solicitud.precio()),
                solicitud.numeroCuotas()));
        auditarCatalogo(paquete, "creado");
        return PaqueteDetalle.desde(paquete);
    }

    /** Edita el catalogo; los paquetes ya asignados conservan lo que congelaron. */
    @Transactional
    public PaqueteDetalle actualizar(Long id, SolicitudGuardarPaquete solicitud) {
        Paquete paquete = catalogo.findById(id).orElseThrow(() -> new PaqueteNoEncontradoException(id));
        if (catalogo.existsByNombreIgnoreCaseAndIdNot(solicitud.nombre(), id)) {
            throw new PaqueteDuplicadoException(solicitud.nombre());
        }
        paquete.actualizar(
                solicitud.nombre(),
                incluidos(solicitud),
                escala(solicitud.precio()),
                solicitud.numeroCuotas());
        if (solicitud.activo() != null) {
            paquete.setActivo(solicitud.activo());
        }
        auditarCatalogo(paquete, "editado");
        return PaqueteDetalle.desde(paquete);
    }

    /** Los procedimientos del paquete con sus sesiones; uno no puede repetirse. */
    private List<ProcedimientoDelPaquete> incluidos(SolicitudGuardarPaquete solicitud) {
        Set<Long> vistos = new HashSet<>();
        List<ProcedimientoDelPaquete> resultado = new ArrayList<>();
        for (SolicitudGuardarPaquete.Incluido incluido : solicitud.procedimientos()) {
            Procedimiento procedimiento = procedimientos.obtener(incluido.idProcedimiento());
            if (!vistos.add(procedimiento.getId())) {
                throw new ProcedimientoRepetidoEnPaqueteException(procedimiento.getNombre());
            }
            resultado.add(new ProcedimientoDelPaquete(procedimiento, incluido.sesiones()));
        }
        return resultado;
    }

    private void auditarCatalogo(Paquete paquete, String que) {
        auditoria.registrar(
                ACCION_CATALOGO_GUARDADO,
                RECURSO_CATALOGO,
                paquete.getId(),
                "Paquete " + paquete.getNombre() + " " + que + ": " + paquete.descripcionProcedimientos()
                        + " por S/ " + paquete.getPrecio() + " en "
                        + paquete.getNumeroCuotas() + " cuotas" + (paquete.isActivo() ? "." : ", desactivado."));
    }

    // --- Paquetes del paciente -----------------------------------------------

    /**
     * Ids de los procedimientos que los paquetes activos del paciente pueden
     * descontar. Sin comprobar alcance: quien llama ya valido la cita.
     */
    @Transactional(readOnly = true)
    public List<Long> procedimientosConPaqueteActivo(Long idPaciente) {
        return paquetes.procedimientosDePaquetesActivos(idPaciente);
    }

    /** Paquetes del paciente, de todas las sedes de su grupo (ADR-127). */
    @Transactional(readOnly = true)
    public List<PaquetePacienteDetalle> delPaciente(Long idPaciente) {
        alcance.exigirVisible(
                pacientes.findById(idPaciente).orElseThrow(() -> new PacienteNoEncontradoException(idPaciente)));
        return detalles(paquetes.findByPaciente_IdOrderByAsignadoEnDescIdDesc(idPaciente));
    }

    /**
     * Asigna un paquete del catalogo en una sede del usuario (RB-04), activa
     * (ADR-111), con un vencimiento por cuota. Congela los valores del
     * catalogo.
     */
    @Transactional
    public PaquetePacienteDetalle asignar(Long idPaciente, SolicitudAsignarPaquete solicitud) {
        contexto.exigirAccesoASede(solicitud.idSede());
        Sede sede = sedes.findById(solicitud.idSede()).orElseThrow(() -> new SedeNoEncontradaException(solicitud.idSede()));
        ServicioSede.exigirActiva(sede);
        Paciente paciente = alcance.exigirVisible(
                pacientes.findById(idPaciente).orElseThrow(() -> new PacienteNoEncontradoException(idPaciente)));
        // La sede que vende el paquete cobra sus cuotas: tiene que ser del grupo del paciente (ADR-127).
        alcance.exigirDelGrupoDe(paciente, sede);
        Paquete paquete = catalogo.findById(solicitud.idPaquete())
                .orElseThrow(() -> new PaqueteNoEncontradoException(solicitud.idPaquete()));
        if (!paquete.isActivo()) {
            throw new PaqueteInactivoException(paquete.getNombre());
        }
        if (solicitud.vencimientos().size() != paquete.getNumeroCuotas()) {
            throw new VencimientosInvalidosException(paquete.getNumeroCuotas());
        }

        PaquetePaciente asignado = paquetes.save(new PaquetePaciente(
                paciente, paquete, sede, solicitud.vencimientos(), usuarioActual(), Instant.now()));
        auditoria.registrar(
                ACCION_ASIGNADO,
                RECURSO_PAQUETE,
                asignado.getId(),
                "Paquete " + asignado.getNombre() + " asignado a " + nombreDe(paciente) + " en " + sede.getNombre()
                        + ": " + asignado.descripcionProcedimientos() + " por S/ " + asignado.getPrecio() + " en "
                        + asignado.getCuotas().size() + " cuotas.");
        return detalles(List.of(asignado)).getFirst();
    }

    /** El paciente deja el paquete: no consume mas sesiones y lo que falta pagar se sigue debiendo. */
    @Transactional
    public PaquetePacienteDetalle abandonar(Long id, String motivo) {
        PaquetePaciente paquete = obtener(id);
        contexto.exigirAccesoASede(paquete.getSede().getId());
        if (paquete.getEstado() == EstadoPaquete.ABANDONADO) {
            throw new PaqueteYaAbandonadoException(id);
        }
        paquete.abandonar(motivo, usuarioActual(), Instant.now());
        auditoria.registrar(
                ACCION_ABANDONADO,
                RECURSO_PAQUETE,
                id,
                "Paquete " + paquete.getNombre() + " de " + nombreDe(paciente(paquete)) + " abandonado. " + motivo);
        return detalles(List.of(paquete)).getFirst();
    }

    /** Cobra una cuota en la sede del paquete; el pago queda en su caja (ADR-115) y en la auditoria. */
    @Transactional
    public PaquetePacienteDetalle pagarCuota(Long id, int numero, SolicitudPagarCuota solicitud) {
        PaquetePaciente paquete = obtener(id);
        contexto.exigirAccesoASede(paquete.getSede().getId());
        CuotaPaquete cuota = cuota(paquete, numero);
        if (cuota.estaPagada()) {
            throw new CuotaYaPagadaException(numero);
        }
        Pago pago = pagos.registrar(
                paquete.getSede(),
                TipoPago.CUOTA,
                cuota.getImporte(),
                solicitud.descuento(),
                solicitud.motivoDescuento(),
                solicitud.metodoPago(),
                "Cuota " + numero + " de " + paquete.getCuotas().size() + " · " + paquete.getNombre() + " · "
                        + nombreDe(paciente(paquete)),
                usuarioActual(),
                Instant.now());
        cuota.setPago(pago);
        return detalles(List.of(paquete)).getFirst();
    }

    /** Anula el pago vigente de la cuota, con motivo; la cuota vuelve a deberse. */
    @Transactional
    public PaquetePacienteDetalle anularPagoCuota(Long id, int numero, String motivo) {
        PaquetePaciente paquete = obtener(id);
        contexto.exigirAccesoASede(paquete.getSede().getId());
        CuotaPaquete cuota = cuota(paquete, numero);
        if (!cuota.estaPagada()) {
            throw new CuotaSinPagoException(numero);
        }
        pagos.anular(cuota.getPago(), motivo, usuarioActual(), Instant.now());
        return detalles(List.of(paquete)).getFirst();
    }

    // --- Sesiones: las consume la atencion -----------------------------------

    /**
     * Apunta cada procedimiento realizado de la atencion al paquete cuya
     * sesion consume. Uno que ya consumia antes de corregir la atencion
     * conserva su paquete ({@code anteriores}, por id de procedimiento); uno
     * nuevo toma una sesion del paquete activo mas antiguo del paciente que
     * incluya ese procedimiento y aun tenga sesiones de el: un paquete de
     * 4 de Laser y 2 de Curacion descuenta de cada uno por separado. Devuelve los paquetes cuyo uso cambio,
     * para {@link #recalcularEstados} una vez guardada la atencion.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Set<PaquetePaciente> asignarSesiones(Atencion atencion, Map<Long, PaquetePaciente> anteriores) {
        Set<PaquetePaciente> afectados = new LinkedHashSet<>(anteriores.values());
        Paciente paciente = atencion.getCita().getPaciente();
        if (paciente == null) {
            return afectados;
        }
        for (ProcedimientoRealizado realizado : atencion.getProcedimientos()) {
            Long idProcedimiento = realizado.getProcedimiento().getId();
            PaquetePaciente previo = anteriores.get(idProcedimiento);
            if (previo != null) {
                realizado.setPaquete(previo);
                continue;
            }
            for (PaquetePaciente candidato : paquetes.activosDelProcedimiento(paciente.getId(), idProcedimiento)) {
                long usadas = paquetes.contarSesionesSin(candidato.getId(), idProcedimiento, atencion.getId());
                if (usadas < candidato.sesionesDe(idProcedimiento)) {
                    realizado.setPaquete(candidato);
                    afectados.add(candidato);
                    break;
                }
            }
        }
        return afectados;
    }

    /** Completado o Activo segun las sesiones usadas, tras guardar la atencion. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recalcularEstados(Collection<PaquetePaciente> afectados) {
        if (afectados.isEmpty()) {
            return;
        }
        paquetes.flush();
        Map<Long, Long> usadas = sesionesUsadas(afectados.stream().map(PaquetePaciente::getId).toList());
        for (PaquetePaciente paquete : afectados) {
            paquete.recalcularEstado(usadas.getOrDefault(paquete.getId(), 0L));
        }
    }

    /**
     * "Sesion 2 de 4" de cada procedimiento de la atencion que consumio un
     * paquete, por id de procedimiento: se numera dentro de ese procedimiento
     * del paquete (ADR-125; varios procedimientos desde el 2026-12-10).
     */
    @Transactional(readOnly = true)
    public Map<Long, Integer> numeroDeSesion(Atencion atencion) {
        Map<Long, Integer> numeros = new HashMap<>();
        for (ProcedimientoRealizado realizado : atencion.getProcedimientos()) {
            if (realizado.getPaquete() == null) {
                continue;
            }
            Long idProcedimiento = realizado.getProcedimiento().getId();
            int numero = 0;
            for (PaquetePacienteRepository.SesionUsada sesion : paquetes.sesionesUsadas(realizado.getPaquete().getId())) {
                if (!sesion.getIdProcedimiento().equals(idProcedimiento)) {
                    continue;
                }
                numero++;
                if (sesion.getIdCita().equals(atencion.getCita().getId())) {
                    numeros.put(idProcedimiento, numero);
                }
            }
        }
        return numeros;
    }

    // --- Avisos ----------------------------------------------------------------

    /**
     * Cuotas sin pago vigente de los paquetes vendidos en la sede, vencidas o
     * que vencen dentro de los dias de aviso de Parametros (ADR-125).
     */
    @Transactional(readOnly = true)
    public List<CuotaPaquete> cuotasParaAvisar(Long idSede) {
        LocalDate hasta = hoy().plusDays(parametros.diasAvisoCuota());
        return cuotas.impagasDeLaSedeHasta(idSede, hasta);
    }

    public LocalDate hoy() {
        return LocalDate.now(clinica.zona());
    }

    // --- Utilidades ------------------------------------------------------------

    private List<PaquetePacienteDetalle> detalles(List<PaquetePaciente> lista) {
        if (lista.isEmpty()) {
            return List.of();
        }
        List<Long> ids = lista.stream().map(PaquetePaciente::getId).toList();
        Map<Long, Long> usadas = sesionesUsadas(ids);
        Map<Long, Map<Long, Long>> usadasPorProcedimiento = paquetes.contarSesionesPorProcedimiento(ids).stream()
                .collect(Collectors.groupingBy(
                        PaquetePacienteRepository.SesionesPorProcedimiento::getIdPaquete,
                        Collectors.toMap(
                                PaquetePacienteRepository.SesionesPorProcedimiento::getIdProcedimiento,
                                PaquetePacienteRepository.SesionesPorProcedimiento::getTotal)));
        Map<Long, List<CuotaPaquete>> cuotasPorPaquete = cuotas.deLosPaquetes(ids).stream()
                .collect(Collectors.groupingBy(cuota -> cuota.getPaquete().getId()));
        LocalDate hoy = hoy();
        LocalDate avisoHasta = hoy.plusDays(parametros.diasAvisoCuota());

        List<PaquetePacienteDetalle> resultado = new ArrayList<>();
        for (PaquetePaciente paquete : lista) {
            List<CuotaDetalle> detalleCuotas = new ArrayList<>();
            int pagadas = 0;
            BigDecimal saldo = BigDecimal.ZERO;
            for (CuotaPaquete cuota : cuotasPorPaquete.getOrDefault(paquete.getId(), List.of())) {
                EstadoCuota estado = estadoDe(cuota, hoy, avisoHasta);
                if (estado == EstadoCuota.PAGADA) {
                    pagadas++;
                } else {
                    saldo = saldo.add(cuota.getImporte());
                }
                detalleCuotas.add(new CuotaDetalle(
                        cuota.getNumero(),
                        cuota.getImporte(),
                        cuota.getVenceEl(),
                        estado,
                        cuota.getPago() == null ? null : PagoDetalle.desde(cuota.getPago())));
            }
            List<PaquetePacienteRepository.SesionUsada> usadasDetalle = paquetes.sesionesUsadas(paquete.getId());
            List<SesionPaquete> sesiones = new ArrayList<>();
            for (int i = 0; i < usadasDetalle.size(); i++) {
                PaquetePacienteRepository.SesionUsada sesion = usadasDetalle.get(i);
                sesiones.add(new SesionPaquete(
                        i + 1, sesion.getIdCita(), sesion.getFecha(), sesion.getSede(), sesion.getProcedimiento()));
            }
            Map<Long, Long> usadasDelPaquete = usadasPorProcedimiento.getOrDefault(paquete.getId(), Map.of());
            resultado.add(new PaquetePacienteDetalle(
                    paquete.getId(),
                    paquete.getNombre(),
                    paquete.getProcedimientos().stream()
                            .map(uno -> ProcedimientoDelPaqueteDetalle.desde(
                                    uno,
                                    usadasDelPaquete
                                            .getOrDefault(uno.getProcedimiento().getId(), 0L)
                                            .intValue()))
                            .toList(),
                    SedeResumen.desde(paquete.getSede()),
                    paquete.getSesiones(),
                    usadas.getOrDefault(paquete.getId(), 0L).intValue(),
                    paquete.getPrecio(),
                    paquete.getEstado(),
                    paquete.getMotivoAbandono(),
                    paquete.getAsignadoPor().getNombreParaMostrar(),
                    paquete.getAsignadoEn(),
                    paquete.getAbandonadoPor() == null ? null : paquete.getAbandonadoPor().getNombreParaMostrar(),
                    paquete.getAbandonadoEn(),
                    pagadas,
                    detalleCuotas.size() - pagadas,
                    saldo,
                    detalleCuotas,
                    sesiones));
        }
        return resultado;
    }

    /** Pagada, vencida, por vencer (dentro de los dias de aviso) o pendiente. */
    public static EstadoCuota estadoDe(CuotaPaquete cuota, LocalDate hoy, LocalDate avisoHasta) {
        if (cuota.estaPagada()) {
            return EstadoCuota.PAGADA;
        }
        if (cuota.getVenceEl().isBefore(hoy)) {
            return EstadoCuota.VENCIDA;
        }
        return cuota.getVenceEl().isAfter(avisoHasta) ? EstadoCuota.PENDIENTE : EstadoCuota.POR_VENCER;
    }

    private Map<Long, Long> sesionesUsadas(Collection<Long> ids) {
        return paquetes.contarSesiones(ids).stream()
                .collect(Collectors.toMap(
                        PaquetePacienteRepository.SesionesPorPaquete::getIdPaquete,
                        PaquetePacienteRepository.SesionesPorPaquete::getTotal));
    }

    private PaquetePaciente obtener(Long id) {
        PaquetePaciente paquete = paquetes.findConDetalleById(id).orElseThrow(() -> new PaqueteNoEncontradoException(id));
        if (!alcance.puedeVer(paquete.getPaciente())) {
            throw new PaqueteNoEncontradoException(id);
        }
        return paquete;
    }

    private static CuotaPaquete cuota(PaquetePaciente paquete, int numero) {
        return paquete.getCuotas().stream()
                .filter(cuota -> cuota.getNumero() == numero)
                .findFirst()
                .orElseThrow(() -> new CuotaNoEncontradaException(paquete.getId(), numero));
    }

    private static Paciente paciente(PaquetePaciente paquete) {
        return paquete.getPaciente();
    }

    private static String nombreDe(Paciente paciente) {
        String nombre = ((paciente.getNombres() == null ? "" : paciente.getNombres()) + " "
                + (paciente.getApellidos() == null ? "" : paciente.getApellidos())).trim();
        return nombre.isEmpty() ? "el paciente " + paciente.getId() : nombre;
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private Usuario usuarioActual() {
        return usuarios.getReferenceById(contexto.exigirUsuarioActual().id());
    }
}
