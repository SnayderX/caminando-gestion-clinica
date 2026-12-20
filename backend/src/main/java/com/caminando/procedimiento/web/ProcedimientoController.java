package com.caminando.procedimiento.web;

import com.caminando.procedimiento.service.ServicioProcedimiento;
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
 * API del catalogo de procedimientos (RF-23, CU-17; ADR-097).
 *
 * <p>El listado esta abierto a cualquier usuario autenticado, porque el
 * formulario de atencion y el de cita lo necesitan; por defecto solo trae los
 * activos. Alta, consulta, edicion y activar/desactivar son del Administrador
 * (RB-17), como Especialistas (ADR-094).
 */
@RestController
@RequestMapping(ProcedimientoController.RUTA_BASE)
public class ProcedimientoController {

    public static final String RUTA_BASE = "/api/procedimientos";


    private final ServicioProcedimiento procedimientos;

    public ProcedimientoController(ServicioProcedimiento procedimientos) {
        this.procedimientos = procedimientos;
    }

    @PostMapping
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ResponseEntity<ProcedimientoDetalle> crear(@Valid @RequestBody SolicitudGuardarProcedimiento solicitud) {
        ProcedimientoDetalle creado = procedimientos.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creado.id())).body(creado);
    }

    @GetMapping
    public List<ProcedimientoDetalle> buscar(
            @RequestParam(required = false) Long idEspecialidad,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return procedimientos.buscar(idEspecialidad, incluirInactivos);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ProcedimientoDetalle consultar(@PathVariable Long id) {
        return procedimientos.consultar(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProcedimientoDetalle editar(
            @PathVariable Long id, @Valid @RequestBody SolicitudGuardarProcedimiento solicitud) {
        return procedimientos.editar(id, solicitud);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProcedimientoDetalle activar(@PathVariable Long id) {
        return procedimientos.activar(id);
    }

    @PutMapping("/{id}/desactivar")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ProcedimientoDetalle desactivar(@PathVariable Long id) {
        return procedimientos.desactivar(id);
    }
}
