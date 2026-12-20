package com.caminando.especialista.web;

import com.caminando.especialista.service.ServicioEspecialista;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Catalogo de especialidades (ADR-060), de solo lectura como {@code
 * RolController}: existe para que el formulario de especialista pueda
 * ofrecerlas. El catalogo cambia por migracion, no desde la API.
 */
@RestController
@RequestMapping(EspecialidadController.RUTA_BASE)
public class EspecialidadController {

    public static final String RUTA_BASE = "/api/especialidades";

    private final ServicioEspecialista especialistas;

    public EspecialidadController(ServicioEspecialista especialistas) {
        this.especialistas = especialistas;
    }

    @GetMapping
    public List<EspecialidadResumen> listar() {
        return especialistas.listarEspecialidades();
    }
}
