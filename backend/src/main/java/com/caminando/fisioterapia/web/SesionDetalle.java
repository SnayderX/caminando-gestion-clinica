package com.caminando.fisioterapia.web;

import com.caminando.especialista.web.EspecialistaResumen;
import java.time.Instant;

/**
 * Una sesion dentro del plan, para la lista y la curva de dolor (RF-25). El
 * {@code dolor} es el de la atencion (0-10) y puede faltar; la evolucion es
 * el texto propio de la sesion.
 */
public record SesionDetalle(
        Long id,
        int numero,
        Long idCita,
        Instant fechaCita,
        EspecialistaResumen especialista,
        Integer dolor,
        String evolucion) {}
