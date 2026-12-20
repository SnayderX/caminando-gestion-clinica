package com.caminando.venta.web;

import com.caminando.security.Permisos;
import com.caminando.venta.service.ServicioVentas;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ventas de productos (RF-27, CU-21). Registrar y anular es de Recepcion y
 * Administracion; consultar, de cualquiera de los cuatro roles del sistema
 * (RF-21, ADR-117), Caja incluida sin gestionar. El alcance por sede lo
 * valida el servicio.
 */
@RestController
@RequestMapping(VentaController.RUTA_BASE)
public class VentaController {

    public static final String RUTA_BASE = "/api/ventas";

    private final ServicioVentas servicio;

    public VentaController(ServicioVentas servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public ResponseEntity<VentaDetalle> registrar(@Valid @RequestBody SolicitudRegistrarVenta solicitud) {
        VentaDetalle creada = servicio.registrar(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creada.id())).body(creada);
    }

    @GetMapping
    public PaginaVentas buscar(
            @RequestParam Long idSede,
            @RequestParam(required = false) Long idPaciente,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return servicio.buscar(idSede, idPaciente, pagina, tamano);
    }

    @GetMapping("/{id}")
    public VentaDetalle consultar(@PathVariable Long id) {
        return servicio.consultar(id);
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public VentaDetalle anular(@PathVariable Long id, @Valid @RequestBody SolicitudAnularVenta solicitud) {
        return servicio.anular(id, solicitud);
    }
}
