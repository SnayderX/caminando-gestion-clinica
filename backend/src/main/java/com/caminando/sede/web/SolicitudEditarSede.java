package com.caminando.sede.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Edicion de una sede (CU-03): nombre y datos de contacto. El codigo no viaja
 * aqui porque no cambia nunca (RB-14); el estado se cambia con activar y
 * desactivar.
 */
public record SolicitudEditarSede(
        @NotBlank(message = "es obligatorio")
                @Size(max = RestriccionesSede.MAX_NOMBRE, message = RestriccionesSede.MENSAJE_LARGO)
                String nombre,
        @Size(max = RestriccionesSede.MAX_DIRECCION, message = RestriccionesSede.MENSAJE_LARGO) String direccion,
        @Size(max = RestriccionesSede.MAX_TELEFONO, message = RestriccionesSede.MENSAJE_LARGO) String telefono) {
    public SolicitudEditarSede {
        nombre = RestriccionesSede.normalizar(nombre);
        direccion = RestriccionesSede.normalizar(direccion);
        telefono = RestriccionesSede.normalizar(telefono);
    }
}
