package com.caminando.paciente.web;

import jakarta.validation.constraints.Size;

/**
 * Poner o quitar la marca de paciente problematico (reunion con el cliente
 * del 2026-09-04). Solo Administracion. Con {@code problematico} en verdadero
 * el motivo es obligatorio (lo exige el servicio, porque depende del otro
 * campo); en falso se ignora y la marca queda limpia.
 */
public record SolicitudMarcarProblematico(
        boolean problematico,
        @Size(max = RestriccionesPaciente.MAX_MOTIVO_PROBLEMATICO, message = RestriccionesPaciente.MENSAJE_LARGO)
                String motivo) {

    public SolicitudMarcarProblematico {
        motivo = RestriccionesPaciente.normalizar(motivo);
    }
}
