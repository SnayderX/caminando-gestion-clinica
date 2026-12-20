package com.caminando.parametro.web;

import com.caminando.parametro.service.ServicioParametros;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de parametros del sistema (RF-13, ADR-112): el umbral de inasistencias
 * recurrentes. Leerlos y cambiarlos es del Administrador (RB-17); los demas
 * modulos reciben el umbral dentro de sus propias respuestas (los avisos del
 * dia, la ficha del paciente), no desde aqui.
 */
@RestController
@RequestMapping(ParametroController.RUTA_BASE)
public class ParametroController {

    public static final String RUTA_BASE = "/api/parametros";


    private final ServicioParametros parametros;

    public ParametroController(ServicioParametros parametros) {
        this.parametros = parametros;
    }

    @GetMapping
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ParametrosDetalle consultar() {
        return parametros.consultar();
    }

    @PutMapping
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ParametrosDetalle actualizar(@Valid @RequestBody SolicitudActualizarParametros solicitud) {
        return parametros.actualizar(solicitud);
    }
}
