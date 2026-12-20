package com.caminando.inventario.web;

import com.caminando.inventario.domain.TipoMovimiento;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de existencias y movimientos (RF-26, CU-20; ADR-102).
 *
 * <p>Todo el inventario es de la administracion: consultar existencias y
 * movimientos, registrar movimientos y trasladar. El Administrador en todas
 * las sedes y el Jefe de area en la suya (ADR-123); un traslado exige la sede
 * de origen. Recepcion dejo de verlo por pedido del cliente (reunion del
 * 2026-09-04). El consumo por atencion
 * no tiene ruta: lo produce la atencion, con el rol de quien la registra.
 */
@RestController
@RequestMapping(InventarioController.RUTA_BASE)
@PreAuthorize(Permisos.ADMINISTRACION)
public class InventarioController {

    public static final String RUTA_BASE = "/api/inventario";

    private final ServicioInventario inventario;

    public InventarioController(ServicioInventario inventario) {
        this.inventario = inventario;
    }

    @GetMapping("/existencias")
    public List<ExistenciaDetalle> existencias(@RequestParam Long idSede) {
        return inventario.existencias(idSede);
    }

    /** Historial de la sede; {@code idProducto} y {@code tipo} son filtros opcionales. */
    @GetMapping("/movimientos")
    public PaginaMovimientos movimientos(
            @RequestParam Long idSede,
            @RequestParam(required = false) Long idProducto,
            @RequestParam(required = false) TipoMovimiento tipo,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return inventario.movimientos(idSede, idProducto, tipo, pagina, tamano);
    }

    @PostMapping("/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoDetalle registrar(@Valid @RequestBody SolicitudRegistrarMovimiento solicitud) {
        return inventario.registrar(solicitud);
    }

    @PostMapping("/traslados")
    @ResponseStatus(HttpStatus.CREATED)
    public TrasladoDetalle trasladar(@Valid @RequestBody SolicitudTrasladar solicitud) {
        return inventario.trasladar(solicitud);
    }
}
