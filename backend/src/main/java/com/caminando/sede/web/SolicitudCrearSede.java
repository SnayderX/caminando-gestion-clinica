package com.caminando.sede.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Alta de una sede (CU-03). Solo el Administrador la ejecuta. El codigo se
 * fija aqui y no cambia despues: forma el codigo de cada paciente registrado
 * en la sede (RB-14).
 *
 * <p>{@code idSedeQueComparte} es una sede existente con la que compartira
 * pacientes (ADR-127); nula, la sede nueva no comparte con ninguna. Tampoco
 * cambia despues.
 */
public record SolicitudCrearSede(
        @NotBlank(message = "es obligatorio")
                @Size(
                        min = RestriccionesSede.MIN_CODIGO,
                        max = RestriccionesSede.MAX_CODIGO,
                        message = RestriccionesSede.MENSAJE_CODIGO)
                @Pattern(regexp = RestriccionesSede.PATRON_CODIGO, message = RestriccionesSede.MENSAJE_PATRON_CODIGO)
                String codigo,
        @NotBlank(message = "es obligatorio")
                @Size(max = RestriccionesSede.MAX_NOMBRE, message = RestriccionesSede.MENSAJE_LARGO)
                String nombre,
        @Size(max = RestriccionesSede.MAX_DIRECCION, message = RestriccionesSede.MENSAJE_LARGO) String direccion,
        @Size(max = RestriccionesSede.MAX_TELEFONO, message = RestriccionesSede.MENSAJE_LARGO) String telefono,
        Long idSedeQueComparte) {
    public SolicitudCrearSede {
        codigo = RestriccionesSede.normalizarCodigo(codigo);
        nombre = RestriccionesSede.normalizar(nombre);
        direccion = RestriccionesSede.normalizar(direccion);
        telefono = RestriccionesSede.normalizar(telefono);
    }
}
