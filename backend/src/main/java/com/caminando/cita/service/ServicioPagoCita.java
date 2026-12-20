package com.caminando.cita.service;

import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.mapper.CitaMapper;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.cita.web.CitaDetalle;
import com.caminando.cita.web.SolicitudAnularPagoCita;
import com.caminando.cita.web.SolicitudRegistrarPagoCita;
import com.caminando.paciente.domain.Paciente;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.ParteDePago;
import com.caminando.pago.domain.TipoPago;
import com.caminando.pago.service.ServicioPagos;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import com.caminando.venta.domain.LineaVenta;
import com.caminando.venta.domain.Venta;
import com.caminando.venta.service.ServicioVentas;
import com.caminando.venta.web.VentaDetalle;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cobro de una cita (RF-17 completo; decisiones del equipo del 2026-09-13,
 * ADR-114): un solo pago por el total, con descuento opcional y motivo, que
 * registran Recepcion y Administracion con alcance sobre la sede de la cita
 * (la que la registro: en Biomecanica cobra esa sede aunque la cita se vea
 * en otras, RB-07). Las reglas por rol las declara {@code CitaController};
 * el alcance por sede, aqui.
 *
 * <p>Que se cobra lo decide {@link CobroDeCita}: la atencion registrada o,
 * sin ella, el anticipo de Biomecanica. Anular exige motivo, es una sola vez
 * y deja la cita cobrable de nuevo; cancelar la cita o marcar que no asistio
 * no toca el pago: el reporte de Biomecanica lo saca a la luz y alguien
 * decide.
 */
@Service
public class ServicioPagoCita {

    private final CitaRepository citas;
    private final CobroDeCita cobros;
    private final ServicioPagos pagos;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final AlcanceCitas alcance;
    private final CitaMapper mapper;
    private final ServicioVentas ventas;

    public ServicioPagoCita(
            CitaRepository citas,
            CobroDeCita cobros,
            ServicioPagos pagos,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            AlcanceCitas alcance,
            CitaMapper mapper,
            ServicioVentas ventas) {
        this.citas = citas;
        this.cobros = cobros;
        this.pagos = pagos;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.alcance = alcance;
        this.mapper = mapper;
        this.ventas = ventas;
    }

    /** Registra el pago de la cita (atencion o anticipo). 409 si ya esta pagada o no hay importe. */
    @Transactional
    public CitaDetalle cobrar(Long idCita, SolicitudRegistrarPagoCita solicitud) {
        Cita cita = bloquear(idCita);
        contexto.exigirAccesoASede(cita.getSede().getId());
        if (cita.tienePagoVigente()) {
            throw new CitaYaPagadaException(idCita);
        }
        CobroDeCita.Cobro cobro = cobros.calcular(cita);
        if (cobro == null) {
            throw new CitaSinImporteException(idCita);
        }
        // El anticipo solo tiene sentido mientras la cita sigue en pie.
        if (cobro.tipo() == TipoPago.ANTICIPO && cita.getEstado() != EstadoCita.PENDIENTE) {
            throw new EstadoCitaInvalidoException(idCita, cita.getEstado(), "cobrar el anticipo");
        }
        // Con productos (2026-12-16) las partes cubren atencion y productos:
        // primero se reparten y cada pago se queda con lo suyo.
        List<ParteDePago.Datos> partes = solicitud.partesDelPago();
        List<LineaVenta> productos = List.of();
        ServicioPagos.Reparto reparto = null;
        if (!solicitud.productos().isEmpty()) {
            productos = ventas.prepararLineas(solicitud.productos());
            reparto = pagos.repartir(partes, aCobrarPorLaAtencion(cobro, solicitud), Venta.totalDe(productos));
            partes = reparto.primero();
        }
        Instant ahora = Instant.now();
        Usuario quien = usuarioActual();
        Pago pago = solicitud.precio() != null
                ? pagos.registrarConPrecio(
                        cita.getSede(),
                        cobro.tipo(),
                        cobro.importe(),
                        solicitud.precio(),
                        partes,
                        conceptoDe(cita, cobro.tipo()),
                        quien,
                        ahora)
                : pagos.registrarEnPartes(
                        cita.getSede(),
                        cobro.tipo(),
                        cobro.importe(),
                        solicitud.descuento(),
                        solicitud.motivoDescuento(),
                        partes,
                        conceptoDe(cita, cobro.tipo()),
                        quien,
                        ahora);
        cita.setPago(pago);
        if (reparto != null) {
            Pago pagoDeProductos = pagos.registrarEnPartes(
                    cita.getSede(),
                    TipoPago.VENTA,
                    Venta.totalDe(productos),
                    null,
                    null,
                    reparto.segundo(),
                    "Venta de productos",
                    quien,
                    ahora);
            ventas.registrarConLaCita(cita.getSede(), cita.getPaciente(), productos, pagoDeProductos, idCita);
        }
        return mapper.aDetalle(cita);
    }

    /**
     * Lo que se cobra por la atencion o el anticipo: el precio que fijo
     * Recepcion o el importe menos el descuento. Un descuento mayor que el
     * importe lo rechaza el pago; aqui no baja de cero para poder repartir.
     */
    private static BigDecimal aCobrarPorLaAtencion(CobroDeCita.Cobro cobro, SolicitudRegistrarPagoCita solicitud) {
        if (solicitud.precio() != null) {
            return solicitud.precio().max(BigDecimal.ZERO);
        }
        BigDecimal descuento = solicitud.descuento() == null ? BigDecimal.ZERO : solicitud.descuento();
        return cobro.importe().subtract(descuento).max(BigDecimal.ZERO);
    }

    /** Los productos cobrados con la cita que siguen vigentes (2026-12-16). Caja tambien los ve. */
    @Transactional(readOnly = true)
    public List<VentaDetalle> productosCobrados(Long idCita) {
        Cita cita = alcance.exigirVisible(citas.findById(idCita).orElseThrow(() -> new CitaNoEncontradaException(idCita)));
        contexto.exigirAccesoASede(cita.getSede().getId());
        return ventas.vigentesDeLaCita(idCita);
    }

    /** Anula el pago vigente con motivo; la cita queda cobrable de nuevo. */
    @Transactional
    public CitaDetalle anularPago(Long idCita, SolicitudAnularPagoCita solicitud) {
        Cita cita = bloquear(idCita);
        contexto.exigirAccesoASede(cita.getSede().getId());
        if (cita.getPago() == null) {
            throw new CitaSinPagoException(idCita);
        }
        pagos.anular(cita.getPago(), solicitud.motivo(), usuarioActual(), Instant.now());
        // Los productos cobrados con la atencion se anulan con ella y vuelven al stock (2026-12-16).
        ventas.anularLasDeLaCita(idCita, solicitud.motivo());
        return mapper.aDetalle(cita);
    }

    /** "Anticipo de Biomecánica · Cita 12 · AM-000001 Ana Quispe" */
    private static String conceptoDe(Cita cita, TipoPago tipo) {
        StringBuilder concepto = new StringBuilder(
                tipo == TipoPago.ANTICIPO ? "Anticipo de " + CobroDeCita.ESPECIALIDAD_CON_ANTICIPO : "Atención");
        concepto.append(" · Cita ").append(cita.getId());
        Paciente paciente = cita.getPaciente();
        if (paciente != null) {
            concepto.append(" · ").append(paciente.getCodigo());
            String nombre = ((paciente.getNombres() == null ? "" : paciente.getNombres()) + " "
                    + (paciente.getApellidos() == null ? "" : paciente.getApellidos())).trim();
            if (!nombre.isEmpty()) {
                concepto.append(' ').append(nombre);
            }
        }
        return concepto.toString();
    }

    private Cita bloquear(Long idCita) {
        return alcance.exigirVisible(citas.bloquear(idCita).orElseThrow(() -> new CitaNoEncontradaException(idCita)));
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
