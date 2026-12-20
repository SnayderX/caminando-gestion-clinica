package com.caminando.especialista.web;

import com.caminando.especialista.service.ServicioEspecialista;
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
 * API de especialistas (RF-04, CU-04; ADR-094).
 *
 * <p>El listado sigue abierto a cualquier usuario autenticado, como desde
 * ADR-087: la pantalla de citas lo necesita para elegir especialista (RB-05).
 * Todo lo demas -- alta, consulta, edicion, activar/desactivar -- es del
 * Administrador (RB-17), igual que la gestion de cuentas (ADR-093), porque un
 * especialista es tambien una cuenta (ADR-090).
 */
@RestController
@RequestMapping(EspecialistaController.RUTA_BASE)
public class EspecialistaController {

    public static final String RUTA_BASE = "/api/especialistas";


    private final ServicioEspecialista especialistas;

    public EspecialistaController(ServicioEspecialista especialistas) {
        this.especialistas = especialistas;
    }

    @PostMapping
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ResponseEntity<EspecialistaDetalle> crear(@Valid @RequestBody SolicitudCrearEspecialista solicitud) {
        EspecialistaDetalle creado = especialistas.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creado.id())).body(creado);
    }

    @GetMapping
    public List<EspecialistaListado> buscar(@RequestParam(required = false) Long idSede) {
        return especialistas.buscar(idSede);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public EspecialistaDetalle consultar(@PathVariable Long id) {
        return especialistas.consultar(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public EspecialistaDetalle editar(
            @PathVariable Long id, @Valid @RequestBody SolicitudEditarEspecialista solicitud) {
        return especialistas.editar(id, solicitud);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public EspecialistaDetalle activar(@PathVariable Long id) {
        return especialistas.activar(id);
    }

    @PutMapping("/{id}/desactivar")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public EspecialistaDetalle desactivar(@PathVariable Long id) {
        return especialistas.desactivar(id);
    }
}
