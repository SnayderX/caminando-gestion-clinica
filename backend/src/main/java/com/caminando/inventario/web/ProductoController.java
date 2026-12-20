package com.caminando.inventario.web;

import com.caminando.inventario.domain.UsoProducto;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API del catalogo de productos (RF-26, CU-20; ADR-102).
 *
 * <p>El listado esta abierto a cualquier usuario autenticado, porque los
 * formularios de procedimiento y de atencion lo necesitan; por defecto solo
 * trae los activos. Alta, consulta, edicion, activar/desactivar y los minimos
 * por sede son del Administrador (RB-17), como Procedimientos.
 */
@RestController
@RequestMapping(ProductoController.RUTA_BASE)
public class ProductoController {

    public static final String RUTA_BASE = "/api/productos";


    private final ServicioInventario inventario;

    public ProductoController(ServicioInventario inventario) {
        this.inventario = inventario;
    }

    @PostMapping
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ResponseEntity<ProductoDetalle> crear(@Valid @RequestBody SolicitudGuardarProducto solicitud) {
        ProductoDetalle creado = inventario.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creado.id())).body(creado);
    }

    @GetMapping
    public List<ProductoResumen> buscar(
            @RequestParam(required = false) UsoProducto uso,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return inventario.buscar(uso, incluirInactivos);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ProductoDetalle consultar(@PathVariable Long id) {
        return inventario.consultar(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProductoDetalle editar(@PathVariable Long id, @Valid @RequestBody SolicitudGuardarProducto solicitud) {
        return inventario.editar(id, solicitud);
    }

    @PutMapping("/{id}/minimos")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProductoDetalle definirMinimos(@PathVariable Long id, @Valid @RequestBody SolicitudDefinirMinimos solicitud) {
        return inventario.definirMinimos(id, solicitud);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProductoDetalle activar(@PathVariable Long id) {
        return inventario.activar(id);
    }

    @PutMapping("/{id}/desactivar")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProductoDetalle desactivar(@PathVariable Long id) {
        return inventario.desactivar(id);
    }
}
