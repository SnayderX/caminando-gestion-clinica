package com.caminando.sede.web;

import com.caminando.security.Permisos;
import com.caminando.sede.service.ServicioSede;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * API de sedes (RF-02, CU-03; ADR-111).
 *
 * <p>El listado lo lee cualquier usuario autenticado: alimenta los selectores
 * de sede de pacientes, agenda, usuarios e inventario (ADR-071). Todo lo demas
 * es del Administrador (RB-17): alta, detalle, edicion y activar/desactivar.
 * No hay eliminacion.
 */
@RestController
@RequestMapping(SedeController.RUTA_BASE)
public class SedeController {

    public static final String RUTA_BASE = "/api/sedes";


    private final ServicioSede sedes;

    public SedeController(ServicioSede sedes) {
        this.sedes = sedes;
    }

    @GetMapping
    public List<SedeResumen> listar() {
        return sedes.listar();
    }

    @PostMapping
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ResponseEntity<SedeDetalle> crear(@Valid @RequestBody SolicitudCrearSede solicitud) {
        SedeDetalle creada = sedes.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creada.id())).body(creada);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public SedeDetalle consultar(@PathVariable Long id) {
        return sedes.consultar(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public SedeDetalle editar(@PathVariable Long id, @Valid @RequestBody SolicitudEditarSede solicitud) {
        return sedes.editar(id, solicitud);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public SedeDetalle activar(@PathVariable Long id) {
        return sedes.activar(id);
    }

    @PutMapping("/{id}/desactivar")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public SedeDetalle desactivar(@PathVariable Long id) {
        return sedes.desactivar(id);
    }
}
