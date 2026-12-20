package com.caminando.usuario.web;

import com.caminando.usuario.service.ServicioRol;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consulta de roles (ADR-049).
 *
 * <p>Es de solo lectura y existe para que el formulario de usuarios pueda
 * ofrecer los roles disponibles (CU-02), igual que {@code SedeController}
 * hace con las sedes (ADR-071). No hay alta, edicion ni baja de roles en Fase
 * 1.
 */
@RestController
@RequestMapping(RolController.RUTA_BASE)
public class RolController {

    public static final String RUTA_BASE = "/api/roles";

    private final ServicioRol roles;

    public RolController(ServicioRol roles) {
        this.roles = roles;
    }

    @GetMapping
    public List<RolResumen> listar() {
        return roles.listar();
    }
}
