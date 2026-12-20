package com.caminando.usuario.web;

import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.service.ServicioUsuario;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lo que cada persona hace sobre su propia cuenta (ADR-113). No lleva regla
 * por rol: basta estar autenticado, y el afectado es siempre quien firma la
 * peticion, nunca un identificador que viaje en el cuerpo.
 */
@RestController
@RequestMapping(CuentaController.RUTA_BASE)
public class CuentaController {

    public static final String RUTA_BASE = "/api/cuenta";

    private final ServicioUsuario usuarios;
    private final ContextoSeguridad contexto;

    public CuentaController(ServicioUsuario usuarios, ContextoSeguridad contexto) {
        this.usuarios = usuarios;
        this.contexto = contexto;
    }

    @PutMapping("/contrasena")
    public ResponseEntity<Void> cambiarContrasena(@Valid @RequestBody SolicitudCambiarContrasena solicitud) {
        usuarios.cambiarContrasenaPropia(contexto.exigirUsuarioActual().getUsername(), solicitud);
        return ResponseEntity.noContent().build();
    }
}
