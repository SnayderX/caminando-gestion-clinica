package com.caminando.usuario.web;

import com.caminando.security.Permisos;
import com.caminando.usuario.service.ServicioUsuario;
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
 * API de cuentas de usuario (RF-01, RF-03; CU-02).
 *
 * <p>Toda la gestion de cuentas es del Administrador (RB-17): es el unico rol
 * con permisos administrativos superiores en la nota de dominio "Actores".
 * La matriz de permisos por rol es fija en codigo (RF-21, ADR-117); no hay
 * pantalla para asignar permisos por cuenta.
 */
@RestController
@RequestMapping(UsuarioController.RUTA_BASE)
public class UsuarioController {

    public static final String RUTA_BASE = "/api/usuarios";


    private final ServicioUsuario usuarios;

    public UsuarioController(ServicioUsuario usuarios) {
        this.usuarios = usuarios;
    }

    @PostMapping
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ResponseEntity<UsuarioDetalle> crear(@Valid @RequestBody SolicitudCrearUsuario solicitud) {
        UsuarioDetalle creado = usuarios.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creado.id())).body(creado);
    }

    @GetMapping
    @PreAuthorize(Permisos.ADMINISTRACION)
    public List<UsuarioResumen> buscar() {
        return usuarios.buscar();
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public UsuarioDetalle consultar(@PathVariable Long id) {
        return usuarios.consultar(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public UsuarioDetalle editar(@PathVariable Long id, @Valid @RequestBody SolicitudEditarUsuario solicitud) {
        return usuarios.editar(id, solicitud);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public UsuarioDetalle activar(@PathVariable Long id) {
        return usuarios.activar(id);
    }

    /** Devuelve los intentos de inicio de sesion a una cuenta bloqueada (decision del 2026-12-12). */
    @PutMapping("/{id}/desbloquear")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public UsuarioDetalle desbloquear(@PathVariable Long id) {
        return usuarios.desbloquear(id);
    }

    @PutMapping("/{id}/desactivar")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public UsuarioDetalle desactivar(@PathVariable Long id) {
        return usuarios.desactivar(id);
    }

    /** Restablece la contrasena de una cuenta (ADR-113). El cambio de la propia esta en {@code CuentaController}. */
    @PutMapping("/{id}/contrasena")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ResponseEntity<Void> restablecerContrasena(
            @PathVariable Long id, @Valid @RequestBody SolicitudRestablecerContrasena solicitud) {
        usuarios.restablecerContrasena(id, solicitud);
        return ResponseEntity.noContent().build();
    }
}
