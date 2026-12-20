package com.caminando.fisioterapia.web;

import com.caminando.historiaclinica.web.RestriccionesHistoria;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Apertura o edicion de un plan de tratamiento (RF-25, CU-19). El mismo
 * cuerpo sirve para abrir y para corregir: el {@code PUT} reemplaza los tres
 * datos. El estado no viaja aqui: se cierra por su propia operacion.
 */
public record SolicitudGuardarPlanTratamiento(
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String objetivo,
        @NotNull(message = "son obligatorias") @Positive(message = "deben ser mas de cero") Integer sesionesPrevistas,
        @NotNull(message = "es obligatoria") LocalDate fechaInicio) {

    public SolicitudGuardarPlanTratamiento {
        objetivo = RestriccionesHistoria.normalizar(objetivo);
    }
}
