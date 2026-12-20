package com.caminando.security.web;

import com.caminando.security.ContextoSeguridad;
import com.caminando.security.ServicioAutenticacion;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de autenticacion: login y consulta del contexto del usuario
 * autenticado.
 */
@RestController
@RequestMapping(AutenticacionController.RUTA_BASE)
public class AutenticacionController {

    public static final String RUTA_BASE = "/api/auth";
    public static final String RUTA_LOGIN = RUTA_BASE + "/login";

    private final ServicioAutenticacion autenticacion;
    private final ContextoSeguridad contexto;

    public AutenticacionController(ServicioAutenticacion autenticacion, ContextoSeguridad contexto) {
        this.autenticacion = autenticacion;
        this.contexto = contexto;
    }

    @PostMapping("/login")
    public RespuestaLogin login(@Valid @RequestBody SolicitudLogin solicitud) {
        return RespuestaLogin.desde(
                autenticacion.autenticar(solicitud.identificadorAcceso(), solicitud.contrasena()));
    }

    /** Devuelve el usuario autenticado, sus roles y sus sedes. */
    @GetMapping("/yo")
    public UsuarioSesion usuarioActual() {
        return UsuarioSesion.desde(contexto.exigirUsuarioActual());
    }
}
