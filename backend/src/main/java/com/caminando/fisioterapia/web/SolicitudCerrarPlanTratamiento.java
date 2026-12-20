package com.caminando.fisioterapia.web;

import com.caminando.fisioterapia.domain.EstadoPlanTratamiento;
import com.caminando.historiaclinica.web.RestriccionesHistoria;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cierre de un plan activo: {@code COMPLETADO} o {@code ABANDONADO}. El
 * motivo es obligatorio al abandonar; eso lo valida el servicio porque
 * depende del estado.
 */
public record SolicitudCerrarPlanTratamiento(
        @NotNull(message = "es obligatorio") EstadoPlanTratamiento estado,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String motivo) {

    public SolicitudCerrarPlanTratamiento {
        motivo = RestriccionesHistoria.normalizar(motivo);
    }
}
