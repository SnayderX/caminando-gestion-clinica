package com.caminando.inventario.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.inventario.domain.Existencia;
import com.caminando.inventario.domain.InsumoConsumido;
import com.caminando.inventario.domain.MovimientoInventario;
import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.domain.TipoMovimiento;
import com.caminando.inventario.domain.UsoProducto;
import com.caminando.inventario.mapper.InventarioMapper;
import com.caminando.inventario.repository.ExistenciaRepository;
import com.caminando.inventario.repository.MovimientoInventarioRepository;
import com.caminando.inventario.repository.ProductoRepository;
import com.caminando.inventario.web.AvisoStock;
import com.caminando.inventario.web.ExistenciaDetalle;
import com.caminando.inventario.web.ExistenciaSedeDetalle;
import com.caminando.inventario.web.InsumoSolicitud;
import com.caminando.inventario.web.MovimientoDetalle;
import com.caminando.inventario.web.PaginaMovimientos;
import com.caminando.inventario.web.ProductoDetalle;
import com.caminando.inventario.web.ProductoResumen;
import com.caminando.inventario.web.SolicitudDefinirMinimos;
import com.caminando.inventario.web.SolicitudGuardarProducto;
import com.caminando.inventario.web.SolicitudRegistrarMovimiento;
import com.caminando.inventario.web.SolicitudTrasladar;
import com.caminando.inventario.web.TrasladoDetalle;
import com.caminando.security.ContextoSeguridad;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.sede.web.SedeResumen;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import com.caminando.venta.domain.LineaVenta;
import com.caminando.venta.domain.Venta;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inventario de insumos (Fase 2, ADR-097, ADR-102; RF-26, CU-20).
 *
 * <p>El catalogo de productos y los minimos por sede los escribe el
 * Administrador; los movimientos manuales (entrada, salida, ajuste,
 * traslado) los registran Recepcion y Administracion, siempre dentro de su
 * alcance por sede; el consumo por atencion lo produce la atencion sola
 * ({@link #consumirPorAtencion}). Las reglas por rol se declaran en los
 * controladores; el alcance por sede, aqui.
 *
 * <p>Toda existencia cambia solo por un movimiento, sobre la fila bloqueada
 * (ADR-050), y puede quedar en negativo: lo clinico no se bloquea por
 * inventario (Fase 2, punto C).
 */
@Service
public class ServicioInventario {

    static final String RECURSO_PRODUCTO = "PRODUCTO";
    static final String RECURSO_MOVIMIENTO = "MOVIMIENTO_INVENTARIO";
    static final String ACCION_MINIMOS = "STOCK_MINIMO_DEFINIDO";
    static final String ACCION_MOVIMIENTO = "MOVIMIENTO_INVENTARIO_REGISTRADO";
    static final String ACCION_TRASLADO = "TRASLADO_INVENTARIO_REGISTRADO";
    static final String ACCION_CONSUMO = "CONSUMO_ATENCION_REGISTRADO";
    static final String ACCION_VENTA = "DESCUENTO_VENTA_REGISTRADO";
    static final String ACCION_DEVOLUCION = "DEVOLUCION_VENTA_REGISTRADA";

    /** Indice unico del nombre, creado por {@code V16__inventario.sql}. */
    private static final String INDICE_NOMBRE = "uq_producto_nombre";
    private static final int TAMANO_POR_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;

    private final ProductoRepository productos;
    private final ExistenciaRepository existencias;
    private final MovimientoInventarioRepository movimientos;
    private final SedeRepository sedes;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final ServicioAuditoria auditoria;
    private final InventarioMapper mapper;

    public ServicioInventario(
            ProductoRepository productos,
            ExistenciaRepository existencias,
            MovimientoInventarioRepository movimientos,
            SedeRepository sedes,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            ServicioAuditoria auditoria,
            InventarioMapper mapper) {
        this.productos = productos;
        this.existencias = existencias;
        this.movimientos = movimientos;
        this.sedes = sedes;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.auditoria = auditoria;
        this.mapper = mapper;
    }

    // --- Catalogo de productos -------------------------------------------------

    @Transactional
    public ProductoDetalle crear(SolicitudGuardarProducto solicitud) {
        exigirPrecioCoherente(solicitud);
        Producto producto = new Producto(solicitud.nombre(), solicitud.unidad(), solicitud.uso());
        producto.setPrecioVenta(precioDe(solicitud));
        return detalle(guardar(producto));
    }

    /** Catalogo por nombre; los inactivos solo si se piden; por uso si se indica. */
    @Transactional(readOnly = true)
    public List<ProductoResumen> buscar(UsoProducto uso, boolean incluirInactivos) {
        return productos.buscar(uso, incluirInactivos).stream().map(ProductoResumen::desde).toList();
    }

    @Transactional(readOnly = true)
    public ProductoDetalle consultar(Long id) {
        return detalle(obtener(id));
    }

    @Transactional
    public ProductoDetalle editar(Long id, SolicitudGuardarProducto solicitud) {
        exigirPrecioCoherente(solicitud);
        Producto producto = obtener(id);
        producto.setNombre(solicitud.nombre());
        producto.setUnidad(solicitud.unidad());
        producto.setUso(solicitud.uso());
        producto.setPrecioVenta(precioDe(solicitud));
        return detalle(guardar(producto));
    }

    @Transactional
    public ProductoDetalle activar(Long id) {
        Producto producto = obtener(id);
        producto.setActivo(true);
        return detalle(producto);
    }

    @Transactional
    public ProductoDetalle desactivar(Long id) {
        Producto producto = obtener(id);
        producto.setActivo(false);
        return detalle(producto);
    }

    /** Fija el stock minimo del producto en cada sede indicada (RB-30); crea la existencia en cero si no existia. */
    @Transactional
    public ProductoDetalle definirMinimos(Long id, SolicitudDefinirMinimos solicitud) {
        Producto producto = obtener(id);
        for (SolicitudDefinirMinimos.MinimoSolicitud minimo : solicitud.minimos()) {
            Sede sede = sede(minimo.idSede());
            Existencia existencia = existencias.findByProducto_IdAndSede_Id(producto.getId(), sede.getId())
                    .orElseGet(() -> existencias.save(new Existencia(producto, sede)));
            existencia.setStockMinimo(minimo.stockMinimo());
        }
        auditoria.registrar(
                ACCION_MINIMOS,
                RECURSO_PRODUCTO,
                producto.getId(),
                "Producto " + producto.getNombre() + ": mínimos en " + solicitud.minimos().size() + " sedes.");
        return detalle(producto);
    }

    /** Entidad, para que Procedimiento y Atencion la referencien. */
    @Transactional(readOnly = true)
    public Producto obtener(Long id) {
        return productos.findById(id).orElseThrow(() -> new ProductoNoEncontradoException(id));
    }

    // --- Existencias -------------------------------------------------------------

    /**
     * Todos los productos activos con su existencia en la sede (cero si nunca
     * tuvo movimientos), su minimo y si esta por debajo. Respeta el alcance
     * por sede.
     */
    @Transactional(readOnly = true)
    public List<ExistenciaDetalle> existencias(Long idSede) {
        contexto.exigirAccesoASede(idSede);
        sede(idSede);
        Map<Long, Existencia> porProducto = existencias.findBySede_Id(idSede).stream()
                .collect(Collectors.toMap(existencia -> existencia.getProducto().getId(), Function.identity()));
        return productos.buscar(null, false).stream()
                .map(producto -> {
                    Existencia existencia = porProducto.get(producto.getId());
                    return new ExistenciaDetalle(
                            ProductoResumen.desde(producto),
                            existencia == null ? 0 : existencia.getCantidad(),
                            existencia == null ? 0 : existencia.getStockMinimo(),
                            existencia != null && existencia.estaBajoMinimo());
                })
                .toList();
    }

    /** Productos activos bajo minimo en la sede (RB-30), para los avisos de Inicio y Agenda. */
    @Transactional(readOnly = true)
    public List<AvisoStock> bajoMinimo(Long idSede) {
        return existencias.bajoMinimoEnSede(idSede).stream()
                .map(existencia -> new AvisoStock(
                        ProductoResumen.desde(existencia.getProducto()),
                        existencia.getCantidad(),
                        existencia.getStockMinimo()))
                .toList();
    }

    // --- Movimientos -------------------------------------------------------------

    /**
     * Entrada, salida o ajuste (RF-26). El ajuste recibe la cantidad real
     * contada y el sistema registra la diferencia. Siempre con motivo.
     */
    @Transactional
    public MovimientoDetalle registrar(SolicitudRegistrarMovimiento solicitud) {
        if (!solicitud.tipo().esManual()) {
            throw MovimientoInvalidoException.tipoNoManual(solicitud.tipo());
        }
        contexto.exigirAccesoASede(solicitud.idSede());
        Sede sede = sede(solicitud.idSede());
        Producto producto = obtener(solicitud.idProducto());
        Usuario quien = usuarioActual();
        Existencia existencia = bloquearOCrear(producto, sede);

        int delta = switch (solicitud.tipo()) {
            case ENTRADA -> positiva(solicitud.cantidad());
            case SALIDA -> -positiva(solicitud.cantidad());
            case AJUSTE -> solicitud.cantidad() - existencia.getCantidad();
            default -> throw MovimientoInvalidoException.tipoNoManual(solicitud.tipo());
        };
        if (delta == 0) {
            throw MovimientoInvalidoException.sinDiferencia();
        }

        MovimientoInventario movimiento =
                aplicar(existencia, delta, solicitud.tipo(), solicitud.motivo(), quien, null, null, null);
        auditoria.registrar(
                ACCION_MOVIMIENTO,
                RECURSO_MOVIMIENTO,
                movimiento.getId(),
                solicitud.tipo().etiqueta() + " de " + producto.getNombre() + " en " + sede.getNombre()
                        + ": " + delta + " (quedan " + movimiento.getCantidadResultante() + "). " + solicitud.motivo());
        return mapper.aDetalle(movimiento);
    }

    /** Traslado entre sedes (RB-29): resta en la de origen y suma en la de destino, en una sola operacion. */
    @Transactional
    public TrasladoDetalle trasladar(SolicitudTrasladar solicitud) {
        if (solicitud.idSedeOrigen().equals(solicitud.idSedeDestino())) {
            throw MovimientoInvalidoException.mismaSede();
        }
        contexto.exigirAccesoASede(solicitud.idSedeOrigen());
        Sede origen = sede(solicitud.idSedeOrigen());
        Sede destino = sede(solicitud.idSedeDestino());
        Producto producto = obtener(solicitud.idProducto());
        Usuario quien = usuarioActual();
        int cantidad = positiva(solicitud.cantidad());

        // Se bloquean en orden fijo de sede para que dos traslados cruzados no se esperen mutuamente.
        boolean origenPrimero = origen.getId() < destino.getId();
        Existencia primera = bloquearOCrear(producto, origenPrimero ? origen : destino);
        Existencia segunda = bloquearOCrear(producto, origenPrimero ? destino : origen);
        Existencia enOrigen = origenPrimero ? primera : segunda;
        Existencia enDestino = origenPrimero ? segunda : primera;

        MovimientoInventario salida =
                aplicar(enOrigen, -cantidad, TipoMovimiento.TRASLADO_SALIDA, solicitud.motivo(), quien, null, null, destino);
        MovimientoInventario entrada =
                aplicar(enDestino, cantidad, TipoMovimiento.TRASLADO_ENTRADA, solicitud.motivo(), quien, null, null, origen);
        auditoria.registrar(
                ACCION_TRASLADO,
                RECURSO_MOVIMIENTO,
                salida.getId(),
                cantidad + " de " + producto.getNombre() + " de " + origen.getNombre() + " a " + destino.getNombre()
                        + ". " + solicitud.motivo());
        return new TrasladoDetalle(mapper.aDetalle(salida), mapper.aDetalle(entrada));
    }

    /** Historial de una sede, mas reciente primero, acotado a un producto si se indica. */
    @Transactional(readOnly = true)
    public PaginaMovimientos movimientos(
            Long idSede, Long idProducto, TipoMovimiento tipo, Integer pagina, Integer tamano) {
        contexto.exigirAccesoASede(idSede);
        int numero = pagina == null || pagina < 0 ? 0 : pagina;
        int porPagina = tamano == null || tamano < 1 ? TAMANO_POR_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
        Page<MovimientoInventario> resultado =
                movimientos.buscar(idSede, idProducto, tipo, PageRequest.of(numero, porPagina, Sort.unsorted()));
        return new PaginaMovimientos(
                resultado.getContent().stream().map(mapper::aDetalle).toList(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages());
    }

    // --- Consumo por atencion --------------------------------------------------

    /**
     * Deja la atencion con exactamente los insumos indicados y mueve el stock
     * de la sede de la cita por la diferencia con lo que tenia (RB-28): al
     * registrar, todo es diferencia; al corregir, solo lo que cambio. Si no
     * alcanza, se registra igual y la existencia queda en negativo. Se
     * invoca dentro de la transaccion de la atencion.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void consumirPorAtencion(Atencion atencion, List<InsumoSolicitud> deseados, Usuario quien, String motivo) {
        Map<Long, Integer> nuevos = agrupar(deseados);
        Map<Long, Integer> previos = new LinkedHashMap<>();
        atencion.getInsumos().forEach(insumo -> previos.put(insumo.getProducto().getId(), insumo.getCantidad()));
        if (nuevos.equals(previos)) {
            return;
        }

        Sede sede = atencion.getCita().getSede();
        Set<Long> idsProductos = new LinkedHashSet<>(previos.keySet());
        idsProductos.addAll(nuevos.keySet());
        List<InsumoConsumido> consumidos = new ArrayList<>();
        int cuantos = 0;
        for (Long idProducto : idsProductos) {
            int previo = previos.getOrDefault(idProducto, 0);
            int nuevo = nuevos.getOrDefault(idProducto, 0);
            Producto producto = obtener(idProducto);
            if (nuevo > 0) {
                exigirInsumoAplicable(producto);
                consumidos.add(new InsumoConsumido(producto, nuevo));
            }
            int delta = nuevo - previo;
            if (delta != 0) {
                Existencia existencia = bloquearOCrear(producto, sede);
                aplicar(existencia, -delta, TipoMovimiento.CONSUMO_ATENCION, motivo, quien, atencion, null, null);
                cuantos++;
            }
        }
        atencion.getInsumos().clear();
        atencion.getInsumos().addAll(consumidos);
        auditoria.registrar(
                ACCION_CONSUMO,
                RECURSO_MOVIMIENTO,
                atencion.getId(),
                "Cita " + atencion.getCita().getId() + " en " + sede.getNombre() + ": " + cuantos + " movimientos.");
    }

    // --- Venta de productos (modulo 6) ------------------------------------------

    /**
     * Descuenta de la sede de la venta cada linea (CU-21). Si no alcanza, se
     * registra igual y la existencia queda en negativo, como el consumo por
     * atencion. Se invoca dentro de la transaccion de la venta.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void descontarPorVenta(Venta venta, Usuario quien) {
        moverPorVenta(venta, quien, TipoMovimiento.VENTA, -1, "Venta " + venta.getId());
        auditoria.registrar(
                ACCION_VENTA,
                RECURSO_MOVIMIENTO,
                venta.getId(),
                "Venta " + venta.getId() + " en " + venta.getSede().getNombre() + ": " + venta.getLineas().size()
                        + " productos descontados.");
    }

    /** Devuelve a la sede lo que la venta anulada habia descontado. Se invoca dentro de la transaccion de la anulacion. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void devolverPorVenta(Venta venta, Usuario quien, String motivo) {
        moverPorVenta(venta, quien, TipoMovimiento.ANULACION_VENTA, 1, motivo);
        auditoria.registrar(
                ACCION_DEVOLUCION,
                RECURSO_MOVIMIENTO,
                venta.getId(),
                "Venta " + venta.getId() + " anulada en " + venta.getSede().getNombre() + ": "
                        + venta.getLineas().size() + " productos devueltos. " + motivo);
    }

    /** Bloquea las existencias en orden fijo de producto para que dos ventas cruzadas no se esperen mutuamente. */
    private void moverPorVenta(Venta venta, Usuario quien, TipoMovimiento tipo, int signo, String motivo) {
        List<LineaVenta> lineas = venta.getLineas().stream()
                .sorted(Comparator.comparing(linea -> linea.getProducto().getId()))
                .toList();
        for (LineaVenta linea : lineas) {
            Existencia existencia = bloquearOCrear(linea.getProducto(), venta.getSede());
            aplicar(existencia, signo * linea.getCantidad(), tipo, motivo, quien, null, venta, null);
        }
    }

    /** Un producto se puede vender si esta activo, es de venta y tiene precio (ADR-104). */
    public static boolean esVendible(Producto producto) {
        return producto.isActivo() && producto.getUso().seVende() && producto.getPrecioVenta() != null;
    }

    /** Un producto sirve como insumo si esta activo y no es solo de venta (RB-28). */
    public static void exigirInsumoAplicable(Producto producto) {
        if (!producto.isActivo()) {
            throw new ProductoNoAplicableException(producto.getNombre(), "está desactivado");
        }
        if (!producto.getUso().esInsumo()) {
            throw new ProductoNoAplicableException(producto.getNombre(), "es solo de venta, no un insumo");
        }
    }

    /** Suma las cantidades repetidas de un mismo producto, conservando el orden de llegada. */
    public static Map<Long, Integer> agrupar(List<InsumoSolicitud> insumos) {
        Map<Long, Integer> agrupados = new LinkedHashMap<>();
        for (InsumoSolicitud insumo : insumos) {
            agrupados.merge(insumo.idProducto(), insumo.cantidad(), Integer::sum);
        }
        return agrupados;
    }

    // --- Utilidades --------------------------------------------------------------

    private MovimientoInventario aplicar(
            Existencia existencia,
            int delta,
            TipoMovimiento tipo,
            String motivo,
            Usuario quien,
            Atencion atencion,
            Venta venta,
            Sede contraparte) {
        int resultante = existencia.aplicar(delta);
        MovimientoInventario movimiento =
                new MovimientoInventario(existencia, tipo, delta, resultante, motivo, quien, Instant.now());
        if (atencion != null) {
            movimiento.vincularAtencion(atencion);
        }
        if (venta != null) {
            movimiento.vincularVenta(venta);
        }
        if (contraparte != null) {
            movimiento.vincularSedeContraparte(contraparte);
        }
        return movimientos.save(movimiento);
    }

    private Existencia bloquearOCrear(Producto producto, Sede sede) {
        return existencias.bloquear(producto.getId(), sede.getId())
                .orElseGet(() -> existencias.saveAndFlush(new Existencia(producto, sede)));
    }

    private ProductoDetalle detalle(Producto producto) {
        Map<Long, Existencia> porSede = existencias.findByProducto_Id(producto.getId()).stream()
                .collect(Collectors.toMap(existencia -> existencia.getSede().getId(), Function.identity()));
        List<ExistenciaSedeDetalle> enSedes = sedes.findAll(Sort.by(Sort.Direction.ASC, "nombre")).stream()
                .map(sede -> {
                    Existencia existencia = porSede.get(sede.getId());
                    return new ExistenciaSedeDetalle(
                            SedeResumen.desde(sede),
                            existencia == null ? 0 : existencia.getCantidad(),
                            existencia == null ? 0 : existencia.getStockMinimo());
                })
                .toList();
        return mapper.aDetalle(producto, enSedes);
    }

    /** Un producto que se vende necesita precio; los insumos no se cobran (ADR-104). */
    private static void exigirPrecioCoherente(SolicitudGuardarProducto solicitud) {
        if (solicitud.uso().seVende() && solicitud.precioVenta() == null) {
            throw ProductoInvalidoException.sinPrecioDeVenta();
        }
    }

    /** Un insumo puro no lleva precio aunque venga en la solicitud. */
    private static java.math.BigDecimal precioDe(SolicitudGuardarProducto solicitud) {
        return solicitud.uso().seVende() ? solicitud.precioVenta() : null;
    }

    private static int positiva(int cantidad) {
        if (cantidad <= 0) {
            throw MovimientoInvalidoException.cantidadNoPositiva();
        }
        return cantidad;
    }

    private Sede sede(Long id) {
        return sedes.findById(id).orElseThrow(() -> new SedeNoEncontradaException(id));
    }

    /** Vacia la sesion para que el indice unico se evalue aqui (mismo patron que Procedimiento). */
    private Producto guardar(Producto producto) {
        try {
            return productos.saveAndFlush(producto);
        } catch (DataIntegrityViolationException e) {
            for (Throwable causa = e; causa != null && causa.getCause() != causa; causa = causa.getCause()) {
                if (causa.getMessage() != null && causa.getMessage().contains(INDICE_NOMBRE)) {
                    throw new ProductoDuplicadoException(producto.getNombre());
                }
            }
            throw e;
        }
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
