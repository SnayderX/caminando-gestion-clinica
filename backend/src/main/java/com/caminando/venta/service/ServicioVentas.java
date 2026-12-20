package com.caminando.venta.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.paciente.service.PacienteNoEncontradoException;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.TipoPago;
import com.caminando.pago.service.ServicioPagos;
import com.caminando.security.ContextoSeguridad;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import com.caminando.venta.domain.LineaVenta;
import com.caminando.venta.domain.Venta;
import com.caminando.venta.mapper.VentaMapper;
import com.caminando.venta.repository.VentaRepository;
import com.caminando.venta.web.PaginaVentas;
import com.caminando.venta.web.SolicitudAnularVenta;
import com.caminando.venta.web.SolicitudRegistrarVenta;
import com.caminando.venta.web.VentaDetalle;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Venta de productos (Fase 2, modulo 6; RF-27, CU-21; ADR-097).
 *
 * <p>La registran y la anulan Recepcion y Administracion dentro de su
 * alcance por sede; cualquier usuario con acceso a la sede la consulta (Caja
 * solo consulta, punto D de Fase 2). Las reglas por rol se declaran en el
 * controlador; el alcance por sede, aqui.
 *
 * <p>Una venta nace con su pago por el total, a precio de catalogo congelado,
 * y descuenta el stock de la sede en la misma transaccion. Se anula anulando
 * el pago, con motivo, y el stock vuelve; nada se elimina.
 */
@Service
public class ServicioVentas {

    static final String RECURSO_VENTA = "VENTA";
    static final String ACCION_REGISTRADA = "VENTA_REGISTRADA";
    static final String ACCION_ANULADA = "VENTA_ANULADA";

    private static final int TAMANO_POR_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;

    private final VentaRepository ventas;
    private final PacienteRepository pacientes;
    private final SedeRepository sedes;
    private final UsuarioRepository usuarios;
    private final ServicioInventario inventario;
    private final ServicioPagos pagos;
    private final ContextoSeguridad contexto;
    private final AlcancePacientes alcance;
    private final ServicioAuditoria auditoria;
    private final VentaMapper mapper;

    public ServicioVentas(
            VentaRepository ventas,
            PacienteRepository pacientes,
            SedeRepository sedes,
            UsuarioRepository usuarios,
            ServicioInventario inventario,
            ServicioPagos pagos,
            ContextoSeguridad contexto,
            AlcancePacientes alcance,
            ServicioAuditoria auditoria,
            VentaMapper mapper) {
        this.ventas = ventas;
        this.pacientes = pacientes;
        this.sedes = sedes;
        this.usuarios = usuarios;
        this.inventario = inventario;
        this.pagos = pagos;
        this.contexto = contexto;
        this.alcance = alcance;
        this.auditoria = auditoria;
        this.mapper = mapper;
    }

    /** Registra la venta con su pago y descuenta el stock de la sede (CU-21). */
    @Transactional
    public VentaDetalle registrar(SolicitudRegistrarVenta solicitud) {
        contexto.exigirAccesoASede(solicitud.idSede());
        Sede sede = sede(solicitud.idSede());
        Paciente paciente = solicitud.idPaciente() == null ? null : paciente(solicitud.idPaciente());
        if (paciente != null) {
            // La venta sale en el listado de la sede: solo a pacientes de su grupo (ADR-127).
            alcance.exigirDelGrupoDe(paciente, sede);
        }
        Usuario quien = usuarioActual();
        Instant ahora = Instant.now();
        List<LineaVenta> lineas = lineasDe(solicitud.lineas());

        Pago pago = pagos.registrar(
                sede, TipoPago.VENTA, Venta.totalDe(lineas), solicitud.metodoPago(), "Venta de productos", quien, ahora);
        Venta venta = ventas.saveAndFlush(new Venta(sede, paciente, pago, lineas, quien, ahora));
        pago.describir("Venta " + venta.getId());
        inventario.descontarPorVenta(venta, quien);
        auditoria.registrar(
                ACCION_REGISTRADA,
                RECURSO_VENTA,
                venta.getId(),
                "Venta " + venta.getId() + " en " + sede.getNombre() + " por S/ " + venta.getTotal() + " ("
                        + solicitud.metodoPago().etiqueta() + "), " + lineas.size() + " productos"
                        + (paciente == null ? ", sin ficha." : ", paciente " + paciente.getCodigo() + "."));
        return mapper.aDetalle(venta);
    }

    // --- Productos cobrados con la cita (pedido de la clinica del 2026-12-16) ---

    /**
     * Las lineas con el precio de catalogo, para saber el total antes de
     * cobrar. Mismas reglas que una venta: solo lo activo, de venta y con
     * precio.
     */
    @Transactional(readOnly = true)
    public List<LineaVenta> prepararLineas(List<SolicitudRegistrarVenta.LineaSolicitud> lineas) {
        return lineasDe(lineas);
    }

    /**
     * Registra los productos cobrados junto con la atencion de la cita, con
     * el pago de tipo VENTA que ya repartio el cobro. Quien llama (el cobro
     * de la cita) ya valido la sede y el paciente. Descuenta el stock de la
     * sede, como cualquier venta.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Venta registrarConLaCita(Sede sede, Paciente paciente, List<LineaVenta> lineas, Pago pago, Long idCita) {
        Usuario quien = usuarioActual();
        Venta venta = ventas.saveAndFlush(
                new Venta(sede, paciente, pago, lineas, quien, pago.getRegistradoEn()).cobradaConLaCita(idCita));
        pago.describir("Venta " + venta.getId() + " · cobrada con la cita " + idCita);
        inventario.descontarPorVenta(venta, quien);
        auditoria.registrar(
                ACCION_REGISTRADA,
                RECURSO_VENTA,
                venta.getId(),
                "Venta " + venta.getId() + " en " + sede.getNombre() + " por S/ " + venta.getTotal()
                        + ", cobrada con la cita " + idCita + ", " + lineas.size() + " productos.");
        return venta;
    }

    /** Anular el cobro de la cita anula sus productos y devuelve el stock (2026-12-16). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void anularLasDeLaCita(Long idCita, String motivo) {
        Usuario quien = usuarioActual();
        for (Venta venta : ventas.findByIdCitaOrderByIdAsc(idCita)) {
            if (venta.estaAnulada()) {
                continue;
            }
            pagos.anular(venta.getPago(), motivo, quien, Instant.now());
            inventario.devolverPorVenta(venta, quien, "Anulación del cobro de la cita " + idCita + ": " + motivo);
            auditoria.registrar(
                    ACCION_ANULADA,
                    RECURSO_VENTA,
                    venta.getId(),
                    "Venta " + venta.getId() + " por S/ " + venta.getTotal() + " anulada con el cobro de la cita "
                            + idCita + ". " + motivo);
        }
    }

    /** Las ventas cobradas con la cita que siguen vigentes. Quien llama ya valido el alcance. */
    @Transactional(readOnly = true)
    public List<VentaDetalle> vigentesDeLaCita(Long idCita) {
        return ventas.findByIdCitaOrderByIdAsc(idCita).stream()
                .filter(venta -> !venta.estaAnulada())
                .map(mapper::aDetalle)
                .toList();
    }

    /** Ventas de una sede, mas reciente primero, acotadas a un paciente si se indica. Respeta el alcance por sede. */
    @Transactional(readOnly = true)
    public PaginaVentas buscar(Long idSede, Long idPaciente, Integer pagina, Integer tamano) {
        contexto.exigirAccesoASede(idSede);
        int numero = pagina == null || pagina < 0 ? 0 : pagina;
        int porPagina = tamano == null || tamano < 1 ? TAMANO_POR_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
        Page<Venta> resultado = ventas.buscar(idSede, idPaciente, PageRequest.of(numero, porPagina, Sort.unsorted()));
        return new PaginaVentas(
                resultado.getContent().stream().map(mapper::aResumen).toList(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages());
    }

    @Transactional(readOnly = true)
    public VentaDetalle consultar(Long id) {
        Venta venta = obtener(id);
        contexto.exigirAccesoASede(venta.getSede().getId());
        return mapper.aDetalle(venta);
    }

    /**
     * Anula el pago con motivo (una sola vez) y devuelve el stock a la sede.
     * Bloquea la venta antes de leer el pago, para que dos anulaciones a la
     * vez no devuelvan el stock dos veces.
     */
    @Transactional
    public VentaDetalle anular(Long id, SolicitudAnularVenta solicitud) {
        Venta venta = ventas.bloquear(id).orElseThrow(() -> new VentaNoEncontradaException(id));
        contexto.exigirAccesoASede(venta.getSede().getId());
        Usuario quien = usuarioActual();
        pagos.anular(venta.getPago(), solicitud.motivo(), quien, Instant.now());
        inventario.devolverPorVenta(venta, quien, "Anulación de la venta " + venta.getId() + ": " + solicitud.motivo());
        auditoria.registrar(
                ACCION_ANULADA,
                RECURSO_VENTA,
                venta.getId(),
                "Venta " + venta.getId() + " en " + venta.getSede().getNombre() + " por S/ " + venta.getTotal()
                        + " anulada. " + solicitud.motivo());
        return mapper.aDetalle(venta);
    }

    // --- Utilidades --------------------------------------------------------------

    /**
     * Agrupa las cantidades repetidas de un producto y congela el precio de
     * catalogo. Solo se vende lo activo, de venta y con precio (ADR-104).
     */
    private List<LineaVenta> lineasDe(List<SolicitudRegistrarVenta.LineaSolicitud> solicitadas) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (SolicitudRegistrarVenta.LineaSolicitud linea : solicitadas) {
            cantidades.merge(linea.idProducto(), linea.cantidad(), Integer::sum);
        }
        List<LineaVenta> lineas = new ArrayList<>();
        cantidades.forEach((idProducto, cantidad) -> {
            Producto producto = inventario.obtener(idProducto);
            exigirVendible(producto);
            if (cantidad <= 0) {
                throw VentaInvalidaException.cantidadNoPositiva(producto.getNombre());
            }
            lineas.add(new LineaVenta(producto, cantidad, producto.getPrecioVenta()));
        });
        return lineas;
    }

    private static void exigirVendible(Producto producto) {
        if (!producto.isActivo()) {
            throw VentaInvalidaException.productoNoVendible(producto.getNombre(), "está desactivado");
        }
        if (!producto.getUso().seVende()) {
            throw VentaInvalidaException.productoNoVendible(producto.getNombre(), "es un insumo, no se vende");
        }
        if (producto.getPrecioVenta() == null) {
            throw VentaInvalidaException.productoNoVendible(producto.getNombre(), "no tiene precio de venta");
        }
    }

    private Venta obtener(Long id) {
        return ventas.findConTodoById(id).orElseThrow(() -> new VentaNoEncontradaException(id));
    }

    private Sede sede(Long id) {
        return sedes.findById(id).orElseThrow(() -> new SedeNoEncontradaException(id));
    }

    private Paciente paciente(Long id) {
        return alcance.exigirVisible(
                pacientes.findConSedeById(id).orElseThrow(() -> new PacienteNoEncontradoException(id)));
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
