package com.caminando.caja.service;

import com.caminando.common.exportacion.ArchivoExportado;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.caja.domain.CierreCaja;
import com.caminando.caja.repository.CierreCajaRepository;
import com.caminando.caja.web.CierreCajaDetalle;
import com.caminando.caja.web.CierreCajaResumen;
import com.caminando.caja.web.ResumenCajaDia;
import com.caminando.caja.web.SolicitudCerrarCaja;
import com.caminando.caja.web.TotalPorMetodo;
import com.caminando.caja.web.TotalPorTipo;
import com.caminando.caja.web.TotalesDelDia;
import com.caminando.config.ClinicaProperties;
import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.ParteDePago;
import com.caminando.pago.domain.TipoPago;
import com.caminando.pago.repository.PagoRepository;
import com.caminando.pago.web.PagoDetalle;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.sede.web.SedeResumen;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caja y cierre diario por sede (RF-18; decisiones del equipo del
 * 2026-09-13, puntos 7 a 10; ADR-115).
 *
 * <p>El "dia" de un pago es su {@code registradoEn} en la zona horaria de la
 * clinica. Los totales de un dia se recalculan de los pagos en cada consulta;
 * el cierre solo congela el arqueo (efectivo esperado, contado, diferencia y
 * total cobrado). Cierran Caja y Administracion con alcance sobre la sede; las
 * reglas por rol las declara {@code CajaController}.
 *
 * <p>Un dia cerrado no admite registrar ni anular pagos salvo al
 * Administrador y al Jefe de area de la sede (ADR-123): {@link #exigirDiaAbierto} lo comprueba desde {@code
 * ServicioPagos}, de modo que la venta, la atencion y el anticipo lo heredan
 * sin saberlo.
 */
@Service
public class ServicioCierreCaja {

    static final String RECURSO_CIERRE = "CIERRE_CAJA";
    static final String ACCION_REGISTRADO = "CIERRE_CAJA_REGISTRADO";

    /** Indice unico de sede y fecha, creado por {@code V27__cierre_caja.sql}. */
    private static final String INDICE_SEDE_FECHA = "uq_cierre_caja_sede_fecha";

    private final CierreCajaRepository cierres;
    private final PagoRepository pagos;
    private final SedeRepository sedes;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final ServicioAuditoria auditoria;
    private final ClinicaProperties clinica;
    private final GeneradorPdfCierre pdf;
    private final ExportadorCierre exportador;

    public ServicioCierreCaja(
            CierreCajaRepository cierres,
            PagoRepository pagos,
            SedeRepository sedes,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            ServicioAuditoria auditoria,
            ClinicaProperties clinica,
            GeneradorPdfCierre pdf,
            ExportadorCierre exportador) {
        this.cierres = cierres;
        this.pagos = pagos;
        this.sedes = sedes;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.auditoria = auditoria;
        this.clinica = clinica;
        this.pdf = pdf;
        this.exportador = exportador;
    }

    /** La caja de un dia: totales recalculados y, si ya se cerro, el cierre. Respeta el alcance por sede. */
    @Transactional(readOnly = true)
    public ResumenCajaDia resumenDelDia(Long idSede, LocalDate fecha) {
        contexto.exigirAccesoASede(idSede);
        Sede sede = sede(idSede);
        TotalesDelDia totales = totalesDe(idSede, fecha);
        CierreCajaDetalle cierre = cierres.findBySede_IdAndFecha(idSede, fecha)
                .map(existente -> CierreCajaDetalle.desde(existente, totales))
                .orElse(null);
        return new ResumenCajaDia(SedeResumen.desde(sede), fecha, cierre != null, cierre, totales);
    }

    /**
     * Cierra la caja de una sede en un dia: congela lo esperado (efectivo de
     * los pagos vigentes), lo contado y la diferencia. Un cierre por sede y
     * dia (409), nunca de un dia futuro (400). Se puede cerrar un dia pasado
     * que quedo sin cerrar.
     */
    @Transactional
    public CierreCajaDetalle cerrar(SolicitudCerrarCaja solicitud) {
        contexto.exigirAccesoASede(solicitud.idSede());
        Sede sede = sede(solicitud.idSede());
        LocalDate fecha = solicitud.fecha();
        if (fecha.isAfter(LocalDate.now(clinica.zona()))) {
            throw new CierreFechaInvalidaException();
        }
        if (cierres.existsBySede_IdAndFecha(sede.getId(), fecha)) {
            throw new CierreYaExisteException(sede.getNombre(), fecha);
        }
        TotalesDelDia totales = totalesDe(sede.getId(), fecha);
        String observaciones = solicitud.observaciones() == null || solicitud.observaciones().isBlank()
                ? null
                : solicitud.observaciones().trim();
        CierreCaja cierre = guardar(new CierreCaja(
                sede,
                fecha,
                totales.efectivoEsperado(),
                solicitud.efectivoContado().setScale(2, RoundingMode.HALF_UP),
                totales.totalCobrado(),
                observaciones,
                usuarioActual(),
                Instant.now()));
        auditoria.registrar(
                ACCION_REGISTRADO,
                RECURSO_CIERRE,
                cierre.getId(),
                "Caja de " + sede.getNombre() + " del " + fecha + " cerrada: cobrado S/ " + cierre.getTotalCobrado()
                        + ", efectivo esperado S/ " + cierre.getEfectivoEsperado() + ", contado S/ "
                        + cierre.getEfectivoContado() + ", diferencia S/ " + cierre.getDiferencia() + "."
                        + (observaciones == null ? "" : " " + observaciones));
        return CierreCajaDetalle.desde(cierre, totales);
    }

    /** Cierres de una sede entre dos fechas (inclusive), el mas reciente primero. */
    @Transactional(readOnly = true)
    public List<CierreCajaResumen> listar(Long idSede, LocalDate desde, LocalDate hasta) {
        contexto.exigirAccesoASede(idSede);
        return cierres.listarPorSedeEntre(idSede, desde, hasta).stream().map(CierreCajaResumen::desde).toList();
    }

    @Transactional(readOnly = true)
    public CierreCajaDetalle consultar(Long id) {
        CierreCaja cierre = obtener(id);
        contexto.exigirAccesoASede(cierre.getSede().getId());
        return CierreCajaDetalle.desde(cierre, totalesDe(cierre.getSede().getId(), cierre.getFecha()));
    }

    /** El cierre como PDF A4 con membrete, listo para imprimir o archivar. */
    @Transactional(readOnly = true)
    public ArchivoExportado pdf(Long id) {
        CierreCaja cierre = obtener(id);
        contexto.exigirAccesoASede(cierre.getSede().getId());
        CierreCajaDetalle detalle = CierreCajaDetalle.desde(cierre, totalesDe(cierre.getSede().getId(), cierre.getFecha()));
        byte[] bytes = pdf.generar(
                detalle, clinica.nombre(), cierre.getSede().getDireccion(), cierre.getSede().getTelefono(), clinica.zona());
        return new ArchivoExportado(nombreArchivo(cierre, "pdf"), "application/pdf", bytes);
    }

    /** El cierre como CSV para Excel: arqueo, totales y los pagos del dia. */
    @Transactional(readOnly = true)
    public ArchivoExportado csv(Long id) {
        CierreCaja cierre = obtener(id);
        contexto.exigirAccesoASede(cierre.getSede().getId());
        CierreCajaDetalle detalle = CierreCajaDetalle.desde(cierre, totalesDe(cierre.getSede().getId(), cierre.getFecha()));
        byte[] bytes = exportador.csv(detalle, clinica.nombre(), clinica.zona());
        return new ArchivoExportado(nombreArchivo(cierre, "csv"), "text/csv; charset=UTF-8", bytes);
    }

    /** "cierre-caja-AM-2026-09-13.pdf" */
    private static String nombreArchivo(CierreCaja cierre, String extension) {
        return "cierre-caja-" + cierre.getSede().getCodigo() + "-" + cierre.getFecha() + "." + extension;
    }

    /**
     * Comprueba, antes de registrar o anular un pago, que el dia de ese pago
     * en esa sede no esta cerrado. El Administrador y el Jefe de area pasan igual; devuelve si
     * el dia estaba cerrado para que quien registra lo deje en la auditoria.
     *
     * @return {@code true} si el dia esta cerrado y quien opera es el Administrador
     * @throws DiaCerradoException si el dia esta cerrado y quien opera no es el Administrador
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean exigirDiaAbierto(Sede sede, Instant instante) {
        LocalDate dia = diaDe(instante);
        if (!cierres.existsBySede_IdAndFecha(sede.getId(), dia)) {
            return false;
        }
        // El Jefe de area tambien, solo en su sede: el alcance ya lo exigio quien cobra (ADR-123).
        boolean administracion = contexto.usuarioActual().map(usuario -> usuario.esAdministracion()).orElse(false);
        if (!administracion) {
            throw new DiaCerradoException(sede.getNombre(), dia);
        }
        return true;
    }

    /** Fecha de calendario de un instante en la zona de la clinica. */
    public LocalDate diaDe(Instant instante) {
        return instante.atZone(clinica.zona()).toLocalDate();
    }

    // --- Totales --------------------------------------------------------------

    /**
     * Recorre los pagos del dia una sola vez: los vigentes suman por metodo y
     * por tipo; los anulados solo se cuentan. Todo a dos decimales.
     */
    @Transactional(readOnly = true)
    public TotalesDelDia totalesDe(Long idSede, LocalDate fecha) {
        Instant desde = fecha.atStartOfDay(clinica.zona()).toInstant();
        Instant hasta = fecha.plusDays(1).atStartOfDay(clinica.zona()).toInstant();
        List<Pago> delDia = pagos.listarPorSedeEntre(idSede, desde, hasta);

        Map<MetodoPago, Acumulado> porMetodo = new EnumMap<>(MetodoPago.class);
        Map<TipoPago, Acumulado> porTipo = new EnumMap<>(TipoPago.class);
        int vigentes = 0;
        int anulados = 0;
        BigDecimal montoAnulado = BigDecimal.ZERO;
        BigDecimal importeOriginal = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;
        BigDecimal cobrado = BigDecimal.ZERO;
        List<PagoDetalle> detalles = new ArrayList<>(delDia.size());
        for (Pago pago : delDia) {
            detalles.add(PagoDetalle.desde(pago));
            if (pago.estaAnulado()) {
                anulados++;
                montoAnulado = montoAnulado.add(pago.getMonto());
                continue;
            }
            vigentes++;
            importeOriginal = importeOriginal.add(pago.getImporteOriginal());
            descuentos = descuentos.add(pago.getDescuento());
            cobrado = cobrado.add(pago.getMonto());
            // Un pago dividido suma cada parte a su metodo (decision del 2026-12-10).
            for (ParteDePago parte : pago.getPartes()) {
                porMetodo.computeIfAbsent(parte.getMetodo(), metodo -> new Acumulado()).sumar(parte);
            }
            porTipo.computeIfAbsent(pago.getTipo(), tipo -> new Acumulado()).sumar(pago);
        }

        List<TotalPorMetodo> metodos = new ArrayList<>();
        for (MetodoPago metodo : MetodoPago.values()) {
            Acumulado acumulado = porMetodo.get(metodo);
            if (acumulado != null) {
                metodos.add(new TotalPorMetodo(metodo, metodo.etiqueta(), acumulado.cantidad, escala(acumulado.monto)));
            }
        }
        List<TotalPorTipo> tipos = new ArrayList<>();
        for (TipoPago tipo : TipoPago.values()) {
            Acumulado acumulado = porTipo.get(tipo);
            if (acumulado != null) {
                tipos.add(new TotalPorTipo(
                        tipo,
                        tipo.etiqueta(),
                        acumulado.cantidad,
                        escala(acumulado.importeOriginal),
                        escala(acumulado.descuento),
                        escala(acumulado.monto)));
            }
        }
        Acumulado efectivo = porMetodo.get(MetodoPago.EFECTIVO);
        return new TotalesDelDia(
                vigentes,
                escala(importeOriginal),
                escala(descuentos),
                escala(cobrado),
                escala(efectivo == null ? BigDecimal.ZERO : efectivo.monto),
                metodos,
                tipos,
                anulados,
                escala(montoAnulado),
                detalles);
    }

    private static final class Acumulado {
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

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    // --- Utilidades -------------------------------------------------------------

    /** Escribe vaciando la sesion para que dos cierres a la vez choquen aqui con el indice unico (mismo patron que ServicioUsuario). */
    private CierreCaja guardar(CierreCaja cierre) {
        try {
            return cierres.saveAndFlush(cierre);
        } catch (DataIntegrityViolationException e) {
            if (chocaConElIndice(e)) {
                throw new CierreYaExisteException(cierre.getSede().getNombre(), cierre.getFecha());
            }
            throw e;
        }
    }

    private static boolean chocaConElIndice(DataIntegrityViolationException e) {
        for (Throwable causa = e; causa != null && causa.getCause() != causa; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(INDICE_SEDE_FECHA)) {
                return true;
            }
        }
        return false;
    }

    private CierreCaja obtener(Long id) {
        return cierres.findConTodoById(id).orElseThrow(() -> new CierreNoEncontradoException(id));
    }

    private Sede sede(Long id) {
        return sedes.findById(id).orElseThrow(() -> new SedeNoEncontradaException(id));
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
