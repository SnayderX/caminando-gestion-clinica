package com.caminando.reporte.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.domain.ProcedimientoRealizado;
import com.caminando.atencion.repository.AtencionRepository;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.ConfirmacionCita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.cita.service.ServicioCita;
import com.caminando.common.exportacion.ArchivoExportado;
import com.caminando.config.ClinicaProperties;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.paciente.domain.Paciente;
import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.ParteDePago;
import com.caminando.pago.domain.TipoPago;
import com.caminando.pago.repository.PagoRepository;
import com.caminando.parametro.service.ServicioParametros;
import com.caminando.security.ContextoSeguridad;
import com.caminando.security.UsuarioAutenticado;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.sede.web.SedeResumen;
import com.caminando.venta.domain.LineaVenta;
import com.caminando.venta.domain.Venta;
import com.caminando.venta.repository.VentaRepository;
import com.caminando.reporte.web.ColumnaReporte;
import com.caminando.reporte.web.FiltrosReporte;
import com.caminando.reporte.web.IndicadorReporte;
import com.caminando.reporte.web.PuntoSerie;
import com.caminando.reporte.web.ReporteDetalle;
import com.caminando.reporte.web.SeccionReporte;
import com.caminando.reporte.web.TipoValor;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los cinco reportes de gestion (RF-19, RF-20; decisiones del equipo del
 * 2026-09-13, puntos 11 y 12; ADR-116): Ingresos, Atenciones, Citas, Ventas y
 * Biomecanica. Ninguno se persiste: cada consulta recorre de nuevo los pagos,
 * citas, atenciones o ventas del rango y de las sedes en el alcance del
 * usuario, igual que la caja recalcula sus totales (ADR-115). El "dia" de un
 * dato es su instante en la zona horaria de la clinica.
 *
 * <p>Lo ven Caja y Administracion (punto 12); las reglas por rol las declara
 * {@code ReporteController}. El alcance por sede lo valida este servicio:
 * con {@code idSede} exige acceso a esa sede; sin el, el Administrador ve
 * todas y el resto, las suyas.
 */
@Service
public class ServicioReportes {

    static final int RANGO_MAXIMO_DIAS = 366;
    private static final Set<String> NOMBRES = Set.of("ingresos", "atenciones", "citas", "ventas", "biomecanica");

    private final PagoRepository pagoRepository;
    private final CitaRepository citaRepository;
    private final AtencionRepository atencionRepository;
    private final VentaRepository ventaRepository;
    private final SedeRepository sedeRepository;
    private final EspecialistaRepository especialistaRepository;
    private final ContextoSeguridad contexto;
    private final ClinicaProperties clinica;
    private final ServicioParametros parametros;
    private final ExportadorReporte exportador;

    public ServicioReportes(
            PagoRepository pagoRepository,
            CitaRepository citaRepository,
            AtencionRepository atencionRepository,
            VentaRepository ventaRepository,
            SedeRepository sedeRepository,
            EspecialistaRepository especialistaRepository,
            ContextoSeguridad contexto,
            ClinicaProperties clinica,
            ServicioParametros parametros,
            ExportadorReporte exportador) {
        this.pagoRepository = pagoRepository;
        this.citaRepository = citaRepository;
        this.atencionRepository = atencionRepository;
        this.ventaRepository = ventaRepository;
        this.sedeRepository = sedeRepository;
        this.especialistaRepository = especialistaRepository;
        this.contexto = contexto;
        this.clinica = clinica;
        this.parametros = parametros;
        this.exportador = exportador;
    }

    @Transactional(readOnly = true)
    public ReporteDetalle generar(String nombre, Long idSede, LocalDate desde, LocalDate hasta, Long idEspecialista) {
        validarNombre(nombre);
        validarRango(desde, hasta);
        List<Sede> sedes = resolverSedes(idSede);
        return generarConSedes(nombre, sedes, desde, hasta, idEspecialista);
    }

    /** El reporte como CSV para Excel: cabecera con los filtros, los indicadores y cada seccion con sus totales. */
    @Transactional(readOnly = true)
    public ArchivoExportado csv(String nombre, Long idSede, LocalDate desde, LocalDate hasta, Long idEspecialista) {
        validarNombre(nombre);
        validarRango(desde, hasta);
        List<Sede> sedes = resolverSedes(idSede);
        ReporteDetalle detalle = generarConSedes(nombre, sedes, desde, hasta, idEspecialista);
        byte[] bytes = exportador.csv(detalle);
        return new ArchivoExportado(nombreArchivo(nombre, desde, hasta, "csv"), "text/csv; charset=UTF-8", bytes);
    }

    /** El reporte como PDF A4 con membrete: la sede y su direccion/telefono solo cuando el alcance es de una sola. */
    @Transactional(readOnly = true)
    public ArchivoExportado pdf(String nombre, Long idSede, LocalDate desde, LocalDate hasta, Long idEspecialista) {
        validarNombre(nombre);
        validarRango(desde, hasta);
        List<Sede> sedes = resolverSedes(idSede);
        ReporteDetalle detalle = generarConSedes(nombre, sedes, desde, hasta, idEspecialista);
        String direccion = sedes.size() == 1 ? sedes.get(0).getDireccion() : null;
        String telefono = sedes.size() == 1 ? sedes.get(0).getTelefono() : null;
        byte[] bytes = exportador.pdf(detalle, direccion, telefono);
        return new ArchivoExportado(nombreArchivo(nombre, desde, hasta, "pdf"), "application/pdf", bytes);
    }

    // --- Validacion y alcance --------------------------------------------------------------

    private static void validarNombre(String nombre) {
        if (!NOMBRES.contains(nombre)) {
            throw new ReporteNoEncontradoException(nombre);
        }
    }

    private static void validarRango(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde) || ChronoUnit.DAYS.between(desde, hasta) > RANGO_MAXIMO_DIAS) {
            throw new ReporteRangoInvalidoException();
        }
    }

    /** Con {@code idSede}, esa sede si el usuario tiene acceso; sin el, el Administrador ve todas y el resto las suyas. */
    private List<Sede> resolverSedes(Long idSede) {
        if (idSede != null) {
            contexto.exigirAccesoASede(idSede);
            return List.of(sedeRepository.findById(idSede).orElseThrow(() -> new SedeNoEncontradaException(idSede)));
        }
        UsuarioAutenticado usuario = contexto.exigirUsuarioActual();
        List<Sede> sedes = new ArrayList<>(
                usuario.esAdministrador() ? sedeRepository.findAll() : sedeRepository.findAllById(usuario.idsSedes()));
        sedes.sort(Comparator.comparing(Sede::getNombre));
        return sedes;
    }

    private ReporteDetalle generarConSedes(String nombre, List<Sede> sedes, LocalDate desde, LocalDate hasta, Long idEspecialista) {
        ZoneId zona = clinica.zona();
        Instant desdeInstante = desde.atStartOfDay(zona).toInstant();
        Instant hastaInstante = hasta.plusDays(1).atStartOfDay(zona).toInstant();
        List<Long> idsSedes = sedes.stream().map(Sede::getId).toList();
        FiltrosReporte filtros = new FiltrosReporte(
                sedes.stream().map(SedeResumen::desde).toList(), desde, hasta, nombreEspecialista(idEspecialista));
        return switch (nombre) {
            case "ingresos" -> ingresos(filtros, idsSedes, desdeInstante, hastaInstante, desde, hasta, zona);
            case "atenciones" -> atenciones(filtros, idsSedes, desdeInstante, hastaInstante, desde, hasta, zona, idEspecialista);
            case "citas" -> citas(filtros, idsSedes, desdeInstante, hastaInstante, zona);
            case "ventas" -> ventas(filtros, idsSedes, desdeInstante, hastaInstante);
            case "biomecanica" -> biomecanica(filtros, idsSedes, desdeInstante, hastaInstante);
            default -> throw new ReporteNoEncontradoException(nombre);
        };
    }

    private String nombreEspecialista(Long idEspecialista) {
        if (idEspecialista == null) {
            return null;
        }
        return especialistaRepository.findById(idEspecialista).map(Especialista::getNombre).orElse(null);
    }

    // --- Ingresos --------------------------------------------------------------

    private ReporteDetalle ingresos(
            FiltrosReporte filtros, List<Long> idsSedes, Instant desdeInstante, Instant hastaInstante,
            LocalDate desde, LocalDate hasta, ZoneId zona) {
        record ClaveMetodo(String sede, MetodoPago metodo) {}
        record ClaveTipo(String sede, TipoPago tipo) {}

        List<Pago> lista = pagoRepository.listarPorSedesEntre(idsSedes, desdeInstante, hastaInstante);

        BigDecimal cobrado = BigDecimal.ZERO;
        BigDecimal importeOriginal = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;
        BigDecimal montoAnulado = BigDecimal.ZERO;
        int vigentes = 0;
        int anulados = 0;
        Map<ClaveMetodo, AcumuladoPago> porMetodo = new LinkedHashMap<>();
        Map<ClaveTipo, AcumuladoPago> porTipo = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> porDia = new LinkedHashMap<>();
        List<Map<String, Object>> filasAnulados = new ArrayList<>();

        for (Pago pago : lista) {
            String nombreSede = pago.getSede().getNombre();
            if (pago.estaAnulado()) {
                anulados++;
                montoAnulado = montoAnulado.add(pago.getMonto());
                Map<String, Object> fila = new LinkedHashMap<>();
                fila.put("fecha", pago.getRegistradoEn());
                fila.put("sede", nombreSede);
                fila.put("concepto", pago.getConcepto());
                fila.put("metodo", pago.descripcionMetodo());
                fila.put("monto", escala(pago.getMonto()));
                fila.put("motivo", pago.getMotivoAnulacion());
                filasAnulados.add(fila);
                continue;
            }
            vigentes++;
            cobrado = cobrado.add(pago.getMonto());
            importeOriginal = importeOriginal.add(pago.getImporteOriginal());
            descuentos = descuentos.add(pago.getDescuento());
            // Un pago dividido suma cada parte a su metodo (decision del 2026-12-10).
            for (ParteDePago parte : pago.getPartes()) {
                porMetodo.computeIfAbsent(new ClaveMetodo(nombreSede, parte.getMetodo()), k -> new AcumuladoPago())
                        .sumar(parte);
            }
            porTipo.computeIfAbsent(new ClaveTipo(nombreSede, pago.getTipo()), k -> new AcumuladoPago()).sumar(pago);
            porDia.merge(pago.getRegistradoEn().atZone(zona).toLocalDate(), pago.getMonto(), BigDecimal::add);
        }

        List<Map<String, Object>> filasMetodo = porMetodo.entrySet().stream()
                .sorted(Comparator.<Map.Entry<ClaveMetodo, AcumuladoPago>, String>comparing(e -> e.getKey().sede())
                        .thenComparing(e -> e.getKey().metodo().ordinal()))
                .map(e -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("sede", e.getKey().sede());
                    fila.put("metodo", e.getKey().metodo().etiqueta());
                    fila.put("pagos", e.getValue().cantidad);
                    fila.put("monto", escala(e.getValue().monto));
                    return fila;
                })
                .toList();

        List<Map<String, Object>> filasTipo = porTipo.entrySet().stream()
                .sorted(Comparator.<Map.Entry<ClaveTipo, AcumuladoPago>, String>comparing(e -> e.getKey().sede())
                        .thenComparing(e -> e.getKey().tipo().ordinal()))
                .map(e -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("sede", e.getKey().sede());
                    fila.put("concepto", e.getKey().tipo().etiqueta());
                    fila.put("pagos", e.getValue().cantidad);
                    fila.put("importeOriginal", escala(e.getValue().importeOriginal));
                    fila.put("descuento", escala(e.getValue().descuento));
                    fila.put("monto", escala(e.getValue().monto));
                    return fila;
                })
                .toList();

        List<IndicadorReporte> indicadores = List.of(
                new IndicadorReporte("Cobrado", escala(cobrado), TipoValor.MONEDA, null),
                new IndicadorReporte("Importe original", escala(importeOriginal), TipoValor.MONEDA, null),
                new IndicadorReporte("Descuentos", escala(descuentos), TipoValor.MONEDA, null),
                new IndicadorReporte("Pagos vigentes", vigentes, TipoValor.NUMERO, null),
                new IndicadorReporte(
                        "Anulados", anulados, TipoValor.NUMERO, anulados == 0 ? null : "S/ " + escala(montoAnulado)));

        List<SeccionReporte> secciones = List.of(
                new SeccionReporte(
                        "por-metodo",
                        "Por método de pago",
                        List.of(
                                columna("sede", "Sede", TipoValor.TEXTO),
                                columna("metodo", "Método", TipoValor.TEXTO),
                                columna("pagos", "Pagos", TipoValor.NUMERO),
                                columna("monto", "Monto", TipoValor.MONEDA)),
                        filasMetodo,
                        Map.of("pagos", vigentes, "monto", escala(cobrado)),
                        "Sin pagos vigentes en el rango."),
                new SeccionReporte(
                        "por-tipo",
                        "Por concepto",
                        List.of(
                                columna("sede", "Sede", TipoValor.TEXTO),
                                columna("concepto", "Concepto", TipoValor.TEXTO),
                                columna("pagos", "Pagos", TipoValor.NUMERO),
                                columna("importeOriginal", "Importe original", TipoValor.MONEDA),
                                columna("descuento", "Descuento", TipoValor.MONEDA),
                                columna("monto", "Monto", TipoValor.MONEDA)),
                        filasTipo,
                        Map.of(
                                "pagos", vigentes,
                                "importeOriginal", escala(importeOriginal),
                                "descuento", escala(descuentos),
                                "monto", escala(cobrado)),
                        "Sin pagos vigentes en el rango."),
                new SeccionReporte(
                        "anulados",
                        "Anulados",
                        List.of(
                                columna("fecha", "Fecha", TipoValor.FECHA),
                                columna("sede", "Sede", TipoValor.TEXTO),
                                columna("concepto", "Concepto", TipoValor.TEXTO),
                                columna("metodo", "Método", TipoValor.TEXTO),
                                columna("monto", "Monto", TipoValor.MONEDA),
                                columna("motivo", "Motivo", TipoValor.TEXTO)),
                        filasAnulados,
                        Map.of("monto", escala(montoAnulado)),
                        "Sin pagos anulados en el rango."));

        return new ReporteDetalle(
                "ingresos",
                "Ingresos",
                "Pagos cobrados por método de pago, por concepto y por sede, con las anulaciones aparte.",
                filtros,
                indicadores,
                "Cobrado por día",
                serieDiaria(desde, hasta, porDia),
                secciones,
                generadoPor(),
                Instant.now());
    }

    // --- Atenciones --------------------------------------------------------------

    private ReporteDetalle atenciones(
            FiltrosReporte filtros, List<Long> idsSedes, Instant desdeInstante, Instant hastaInstante,
            LocalDate desde, LocalDate hasta, ZoneId zona, Long idEspecialista) {
        List<Atencion> todas = atencionRepository.listarPorSedesEntre(idsSedes, desdeInstante, hastaInstante);
        List<Atencion> lista = idEspecialista == null
                ? todas
                : todas.stream().filter(a -> idEspecialista.equals(a.getCita().getEspecialista().getId())).toList();

        record InfoEspecialista(String nombre, String especialidades) {}

        Map<Long, InfoEspecialista> infoEspecialista = new LinkedHashMap<>();
        Map<Long, Contador> porEspecialista = new LinkedHashMap<>();
        Map<Long, String> nombreProcedimiento = new LinkedHashMap<>();
        Map<Long, Contador> porProcedimiento = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> porDia = new LinkedHashMap<>();
        BigDecimal importeTotal = BigDecimal.ZERO;

        for (Atencion atencion : lista) {
            Especialista especialista = atencion.getCita().getEspecialista();
            Long idEsp = especialista.getId();
            infoEspecialista.putIfAbsent(
                    idEsp,
                    new InfoEspecialista(
                            especialista.getNombre(),
                            especialista.getEspecialidades().stream()
                                    .map(Especialidad::getNombre)
                                    .sorted()
                                    .collect(Collectors.joining(" · "))));
            BigDecimal importe = atencion.importeTotal();
            porEspecialista.computeIfAbsent(idEsp, k -> new Contador()).sumar(importe);
            importeTotal = importeTotal.add(importe);
            porDia.merge(atencion.getCita().getFechaHoraInicio().atZone(zona).toLocalDate(), BigDecimal.ONE, BigDecimal::add);
            for (ProcedimientoRealizado realizado : atencion.getProcedimientos()) {
                Long idProc = realizado.getProcedimiento().getId();
                nombreProcedimiento.putIfAbsent(idProc, realizado.getProcedimiento().getNombre());
                porProcedimiento.computeIfAbsent(idProc, k -> new Contador()).sumar(realizado.getPrecio());
            }
        }

        List<Map<String, Object>> filasEspecialista = infoEspecialista.entrySet().stream()
                .sorted(Comparator.comparing(e -> e.getValue().nombre()))
                .map(e -> {
                    Contador contador = porEspecialista.get(e.getKey());
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("especialista", e.getValue().nombre());
                    fila.put("especialidades", e.getValue().especialidades());
                    fila.put("atenciones", contador.cantidad);
                    fila.put("importe", escala(contador.total));
                    return fila;
                })
                .toList();

        List<Map<String, Object>> filasProcedimiento = nombreProcedimiento.entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry::getValue))
                .map(e -> {
                    Contador contador = porProcedimiento.get(e.getKey());
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("procedimiento", e.getValue());
                    fila.put("veces", contador.cantidad);
                    fila.put("importe", escala(contador.total));
                    return fila;
                })
                .toList();

        int totalVeces = porProcedimiento.values().stream().mapToInt(c -> c.cantidad).sum();

        List<IndicadorReporte> indicadores = List.of(
                new IndicadorReporte("Atenciones", lista.size(), TipoValor.NUMERO, null),
                new IndicadorReporte("Importe total", escala(importeTotal), TipoValor.MONEDA, null));

        List<SeccionReporte> secciones = List.of(
                new SeccionReporte(
                        "por-especialista",
                        "Por especialista",
                        List.of(
                                columna("especialista", "Especialista", TipoValor.TEXTO),
                                columna("especialidades", "Especialidades", TipoValor.TEXTO),
                                columna("atenciones", "Atenciones", TipoValor.NUMERO),
                                columna("importe", "Importe", TipoValor.MONEDA)),
                        filasEspecialista,
                        Map.of("atenciones", lista.size(), "importe", escala(importeTotal)),
                        "Sin atenciones en el rango."),
                new SeccionReporte(
                        "por-procedimiento",
                        "Por procedimiento",
                        List.of(
                                columna("procedimiento", "Procedimiento", TipoValor.TEXTO),
                                columna("veces", "Veces", TipoValor.NUMERO),
                                columna("importe", "Importe", TipoValor.MONEDA)),
                        filasProcedimiento,
                        Map.of("veces", totalVeces, "importe", escala(importeTotal)),
                        "Sin atenciones en el rango."));

        return new ReporteDetalle(
                "atenciones",
                "Atenciones",
                "Atenciones realizadas por especialista y por procedimiento, con su importe congelado.",
                filtros,
                indicadores,
                "Atenciones por día",
                serieDiaria(desde, hasta, porDia),
                secciones,
                generadoPor(),
                Instant.now());
    }

    // --- Citas --------------------------------------------------------------

    private ReporteDetalle citas(
            FiltrosReporte filtros, List<Long> idsSedes, Instant desdeInstante, Instant hastaInstante, ZoneId zona) {
        List<Cita> todas = citaRepository.listarPorSedesEntre(idsSedes, desdeInstante, hastaInstante);
        // Una cita Disponible todavia no tiene paciente: no es una cita real todavia, se excluye de este reporte.
        List<Cita> lista = todas.stream().filter(c -> c.getEstado() != EstadoCita.DISPONIBLE).toList();
        int total = lista.size();

        Map<EstadoCita, Integer> porEstado = new EnumMap<>(EstadoCita.class);
        Map<ConfirmacionCita, Integer> porConfirmacion = new EnumMap<>(ConfirmacionCita.class);
        Map<Long, Paciente> pacientes = new LinkedHashMap<>();
        Map<Long, Integer> inasistenciasPorPaciente = new LinkedHashMap<>();

        for (Cita cita : lista) {
            porEstado.merge(cita.getEstado(), 1, Integer::sum);
            if (cita.getConfirmacion() != null) {
                porConfirmacion.merge(cita.getConfirmacion(), 1, Integer::sum);
            }
            if (cita.getEstado() == EstadoCita.NO_ASISTIO && cita.getPaciente() != null) {
                pacientes.putIfAbsent(cita.getPaciente().getId(), cita.getPaciente());
                inasistenciasPorPaciente.merge(cita.getPaciente().getId(), 1, Integer::sum);
            }
        }
        int atendidas = porEstado.getOrDefault(EstadoCita.ATENDIDO, 0);
        int noAsistio = porEstado.getOrDefault(EstadoCita.NO_ASISTIO, 0);
        int canceladas = porEstado.getOrDefault(EstadoCita.CANCELADO, 0);
        int pendientes = porEstado.getOrDefault(EstadoCita.PENDIENTE, 0);
        int umbral = parametros.umbralInasistencias();

        List<Map<String, Object>> filasEstado = new ArrayList<>();
        for (EstadoCita estado : new EstadoCita[] {EstadoCita.PENDIENTE, EstadoCita.ATENDIDO, EstadoCita.CANCELADO, EstadoCita.NO_ASISTIO}) {
            int cantidad = porEstado.getOrDefault(estado, 0);
            if (cantidad == 0) {
                continue;
            }
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("estado", etiquetaEstado(estado));
            fila.put("citas", cantidad);
            fila.put("porcentaje", porcentaje(cantidad, total));
            filasEstado.add(fila);
        }

        List<Map<String, Object>> filasConfirmacion = new ArrayList<>();
        for (ConfirmacionCita confirmacion : ConfirmacionCita.values()) {
            int cantidad = porConfirmacion.getOrDefault(confirmacion, 0);
            if (cantidad == 0) {
                continue;
            }
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("confirmacion", etiquetaConfirmacion(confirmacion));
            fila.put("citas", cantidad);
            filasConfirmacion.add(fila);
        }
        int totalConfirmacion = porConfirmacion.values().stream().mapToInt(Integer::intValue).sum();

        List<Map<String, Object>> filasInasistencias = inasistenciasPorPaciente.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().reversed())
                .map(e -> {
                    Paciente paciente = pacientes.get(e.getKey());
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("codigo", paciente.getCodigo());
                    fila.put("paciente", nombreCompleto(paciente));
                    fila.put("celular", paciente.getCelular());
                    fila.put("inasistencias", e.getValue());
                    fila.put("superaUmbral", e.getValue() >= umbral ? "Sí" : "No");
                    return fila;
                })
                .toList();

        List<IndicadorReporte> indicadores = List.of(
                new IndicadorReporte("Citas", total, TipoValor.NUMERO, null),
                new IndicadorReporte("Atendidas", atendidas, TipoValor.NUMERO, null),
                new IndicadorReporte("No asistieron", noAsistio, TipoValor.NUMERO, null),
                new IndicadorReporte("Canceladas", canceladas, TipoValor.NUMERO, null),
                new IndicadorReporte("Pendientes", pendientes, TipoValor.NUMERO, null));

        List<SeccionReporte> secciones = List.of(
                new SeccionReporte(
                        "por-estado",
                        "Por estado",
                        List.of(
                                columna("estado", "Estado", TipoValor.TEXTO),
                                columna("citas", "Citas", TipoValor.NUMERO),
                                columna("porcentaje", "Porcentaje", TipoValor.TEXTO)),
                        filasEstado,
                        Map.of("citas", total),
                        "Sin citas en el rango."),
                new SeccionReporte(
                        "por-confirmacion",
                        "Por confirmación",
                        List.of(columna("confirmacion", "Confirmación", TipoValor.TEXTO), columna("citas", "Citas", TipoValor.NUMERO)),
                        filasConfirmacion,
                        Map.of("citas", totalConfirmacion),
                        "Ninguna cita del rango tiene confirmación registrada."),
                new SeccionReporte(
                        "inasistencias",
                        "Inasistencias por paciente",
                        List.of(
                                columna("codigo", "Código", TipoValor.TEXTO),
                                columna("paciente", "Paciente", TipoValor.TEXTO),
                                columna("celular", "Celular", TipoValor.TEXTO),
                                columna("inasistencias", "Inasistencias", TipoValor.NUMERO),
                                columna("superaUmbral", "Supera el umbral", TipoValor.TEXTO)),
                        filasInasistencias,
                        Map.of("inasistencias", noAsistio),
                        "Ningún paciente faltó en el rango."));

        return new ReporteDetalle(
                "citas",
                "Citas",
                "Citas por estado y por confirmación, con las inasistencias por paciente.",
                filtros,
                indicadores,
                null,
                List.of(),
                secciones,
                generadoPor(),
                Instant.now());
    }

    // --- Ventas --------------------------------------------------------------

    private ReporteDetalle ventas(FiltrosReporte filtros, List<Long> idsSedes, Instant desdeInstante, Instant hastaInstante) {
        List<Venta> lista = ventaRepository.listarPorSedesEntre(idsSedes, desdeInstante, hastaInstante);

        int vigentes = 0;
        int anuladas = 0;
        BigDecimal importe = BigDecimal.ZERO;
        BigDecimal totalAnuladas = BigDecimal.ZERO;
        Map<Long, String> nombreProducto = new LinkedHashMap<>();
        Map<Long, String> unidadProducto = new LinkedHashMap<>();
        Map<Long, Contador> porProducto = new LinkedHashMap<>();
        List<Map<String, Object>> filasAnuladas = new ArrayList<>();

        for (Venta venta : lista) {
            if (venta.estaAnulada()) {
                anuladas++;
                totalAnuladas = totalAnuladas.add(venta.getTotal());
                Map<String, Object> fila = new LinkedHashMap<>();
                fila.put("fecha", venta.getRegistradoEn());
                fila.put("sede", venta.getSede().getNombre());
                fila.put("total", escala(venta.getTotal()));
                fila.put("motivo", venta.getPago().getMotivoAnulacion());
                filasAnuladas.add(fila);
                continue;
            }
            vigentes++;
            importe = importe.add(venta.getTotal());
            for (LineaVenta linea : venta.getLineas()) {
                Long idProducto = linea.getProducto().getId();
                nombreProducto.putIfAbsent(idProducto, linea.getProducto().getNombre());
                unidadProducto.putIfAbsent(idProducto, linea.getProducto().getUnidad());
                porProducto.computeIfAbsent(idProducto, k -> new Contador()).sumar(linea.getCantidad(), linea.importe());
            }
        }

        List<Map<String, Object>> filasProducto = nombreProducto.entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry::getValue))
                .map(e -> {
                    Contador contador = porProducto.get(e.getKey());
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("producto", e.getValue());
                    fila.put("unidad", unidadProducto.get(e.getKey()));
                    fila.put("unidades", contador.cantidad);
                    fila.put("importe", escala(contador.total));
                    return fila;
                })
                .toList();
        int totalUnidades = porProducto.values().stream().mapToInt(c -> c.cantidad).sum();

        List<IndicadorReporte> indicadores = List.of(
                new IndicadorReporte("Ventas vigentes", vigentes, TipoValor.NUMERO, null),
                new IndicadorReporte("Importe", escala(importe), TipoValor.MONEDA, null),
                new IndicadorReporte("Anuladas", anuladas, TipoValor.NUMERO, null));

        List<SeccionReporte> secciones = List.of(
                new SeccionReporte(
                        "por-producto",
                        "Por producto",
                        List.of(
                                columna("producto", "Producto", TipoValor.TEXTO),
                                columna("unidad", "Unidad", TipoValor.TEXTO),
                                columna("unidades", "Unidades", TipoValor.NUMERO),
                                columna("importe", "Importe", TipoValor.MONEDA)),
                        filasProducto,
                        Map.of("unidades", totalUnidades, "importe", escala(importe)),
                        "Sin ventas vigentes en el rango."),
                new SeccionReporte(
                        "anuladas",
                        "Anuladas",
                        List.of(
                                columna("fecha", "Fecha", TipoValor.FECHA),
                                columna("sede", "Sede", TipoValor.TEXTO),
                                columna("total", "Total", TipoValor.MONEDA),
                                columna("motivo", "Motivo", TipoValor.TEXTO)),
                        filasAnuladas,
                        Map.of("total", escala(totalAnuladas)),
                        "Sin ventas anuladas en el rango."));

        return new ReporteDetalle(
                "ventas",
                "Ventas de productos",
                "Ventas de productos del inventario por producto, con las anuladas aparte.",
                filtros,
                indicadores,
                null,
                List.of(),
                secciones,
                generadoPor(),
                Instant.now());
    }

    // --- Biomecanica --------------------------------------------------------------

    private ReporteDetalle biomecanica(FiltrosReporte filtros, List<Long> idsSedes, Instant desdeInstante, Instant hastaInstante) {
        List<Cita> todas = citaRepository.listarPorSedesEntre(idsSedes, desdeInstante, hastaInstante);
        List<Cita> lista = todas.stream()
                .filter(c -> c.getProcedimientoPrevisto() != null
                        && c.getProcedimientoPrevisto().getEspecialidades().stream()
                                .anyMatch(e -> ServicioCita.ESPECIALIDAD_VISIBLE_EN_TODAS_LAS_SEDES.equals(e.getNombre())))
                .toList();

        int conAnticipo = 0;
        int atendidas = 0;
        int pendientes = 0;
        int canceladasNoAsistioConAnticipo = 0;
        BigDecimal montoVigente = BigDecimal.ZERO;
        List<Map<String, Object>> filas = new ArrayList<>();

        for (Cita cita : lista) {
            boolean vigente = cita.tienePagoVigente();
            if (vigente) {
                conAnticipo++;
            }
            if (cita.getEstado() == EstadoCita.ATENDIDO) {
                atendidas++;
            }
            if (cita.getEstado() == EstadoCita.PENDIENTE) {
                pendientes++;
            }
            if ((cita.getEstado() == EstadoCita.CANCELADO || cita.getEstado() == EstadoCita.NO_ASISTIO) && vigente) {
                canceladasNoAsistioConAnticipo++;
            }
            Pago pago = cita.getPago();
            String situacion = pago == null ? "Sin cobrar" : pago.estaAnulado() ? "Pago anulado" : "Anticipo vigente";
            BigDecimal monto = pago == null ? BigDecimal.ZERO : pago.getMonto();
            if (vigente) {
                montoVigente = montoVigente.add(monto);
            }
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("fechaHora", cita.getFechaHoraInicio());
            fila.put("paciente", cita.getPaciente() == null ? "—" : nombreCompleto(cita.getPaciente()));
            fila.put("podologo", cita.estaSinAsignar() ? "Sin asignar" : cita.getEspecialista().getNombre());
            fila.put("sede", cita.getSede().getNombre());
            fila.put("estado", etiquetaEstado(cita.getEstado()));
            fila.put("situacionPago", situacion);
            fila.put("monto", escala(monto));
            filas.add(fila);
        }

        List<IndicadorReporte> indicadores = List.of(
                new IndicadorReporte("Citas", lista.size(), TipoValor.NUMERO, null),
                new IndicadorReporte("Con anticipo vigente", conAnticipo, TipoValor.NUMERO, null),
                new IndicadorReporte("Atendidas", atendidas, TipoValor.NUMERO, null),
                new IndicadorReporte("Pendientes", pendientes, TipoValor.NUMERO, null),
                new IndicadorReporte(
                        "Canceladas o no asistidas con anticipo vigente", canceladasNoAsistioConAnticipo, TipoValor.NUMERO, null));

        List<SeccionReporte> secciones = List.of(new SeccionReporte(
                "citas",
                "Citas de Biomecánica",
                List.of(
                        columna("fechaHora", "Fecha y hora", TipoValor.FECHA),
                        columna("paciente", "Paciente", TipoValor.TEXTO),
                        columna("podologo", "Podólogo", TipoValor.TEXTO),
                        columna("sede", "Sede", TipoValor.TEXTO),
                        columna("estado", "Estado", TipoValor.TEXTO),
                        columna("situacionPago", "Situación del pago", TipoValor.TEXTO),
                        columna("monto", "Monto", TipoValor.MONEDA)),
                filas,
                Map.of("monto", escala(montoVigente)),
                "Sin citas de Biomecánica en el rango."));

        return new ReporteDetalle(
                "biomecanica",
                "Biomecánica y anticipos",
                "Citas con procedimiento previsto de Biomecánica: su anticipo, su estado y su situación de pago.",
                filtros,
                indicadores,
                null,
                List.of(),
                secciones,
                generadoPor(),
                Instant.now());
    }

    // --- Utilidades --------------------------------------------------------------

    private static ColumnaReporte columna(String clave, String etiqueta, TipoValor tipo) {
        return new ColumnaReporte(clave, etiqueta, tipo);
    }

    private static List<PuntoSerie> serieDiaria(LocalDate desde, LocalDate hasta, Map<LocalDate, BigDecimal> valores) {
        List<PuntoSerie> serie = new ArrayList<>();
        for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            serie.add(new PuntoSerie(dia, escala(valores.getOrDefault(dia, BigDecimal.ZERO))));
        }
        return serie;
    }

    private static String porcentaje(int cantidad, int total) {
        if (total == 0) {
            return "0.0%";
        }
        BigDecimal valor = BigDecimal.valueOf(cantidad)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
        return valor.toPlainString() + "%";
    }

    private static String nombreCompleto(Paciente paciente) {
        String nombres = paciente.getNombres() == null ? "" : paciente.getNombres();
        String apellidos = paciente.getApellidos() == null ? "" : paciente.getApellidos();
        String completo = (nombres + " " + apellidos).trim();
        return completo.isEmpty() ? paciente.getCodigo() : completo;
    }

    /** {@link EstadoCita} no trae una etiqueta legible propia: se traduce aqui, solo para los reportes. */
    private static String etiquetaEstado(EstadoCita estado) {
        return switch (estado) {
            case DISPONIBLE -> "Disponible";
            case PENDIENTE -> "Pendiente";
            case ATENDIDO -> "Atendido";
            case CANCELADO -> "Cancelado";
            case NO_ASISTIO -> "No asistió";
        };
    }

    /** {@link ConfirmacionCita} no trae una etiqueta legible propia: se traduce aqui, solo para los reportes. */
    private static String etiquetaConfirmacion(ConfirmacionCita confirmacion) {
        return switch (confirmacion) {
            case PENDIENTE_CONFIRMACION -> "Pendiente de confirmación";
            case CONFIRMADO -> "Confirmado";
            case NO_CONFIRMADO -> "No confirmado";
        };
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private String generadoPor() {
        return contexto.exigirUsuarioActual().nombre();
    }

    private static String nombreArchivo(String nombre, LocalDate desde, LocalDate hasta, String extension) {
        return "reporte-" + nombre + "-" + desde + "-" + hasta + "." + extension;
    }

    /** Suma de importeOriginal, descuento y monto de un grupo de pagos vigentes, con su cantidad. */
    private static final class AcumuladoPago {
        private int cantidad;
        private BigDecimal importeOriginal = BigDecimal.ZERO;
        private BigDecimal descuento = BigDecimal.ZERO;
        private BigDecimal monto = BigDecimal.ZERO;

        void sumar(Pago pago) {
            cantidad++;
            importeOriginal = importeOriginal.add(pago.getImporteOriginal());
            descuento = descuento.add(pago.getDescuento());
            monto = monto.add(pago.getMonto());
        }

        void sumar(ParteDePago parte) {
            cantidad++;
            monto = monto.add(parte.getMonto());
        }
    }

    /** Cuenta y suma genericas: cuantas veces y cuanto, para agrupar por especialista, procedimiento o producto. */
    private static final class Contador {
        private int cantidad;
        private BigDecimal total = BigDecimal.ZERO;

        void sumar(BigDecimal valor) {
            cantidad++;
            total = total.add(valor);
        }

        void sumar(int unidades, BigDecimal valor) {
            cantidad += unidades;
            total = total.add(valor);
        }
    }
}
