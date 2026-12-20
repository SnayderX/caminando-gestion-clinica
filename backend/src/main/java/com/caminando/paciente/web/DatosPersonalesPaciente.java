package com.caminando.paciente.web;

import com.caminando.paciente.domain.TipoDocumento;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Datos personales del paciente: el conjunto exacto de atributos que pueden
 * escribirse y modificarse (ADR-047, ADR-067, ADR-068).
 *
 * <p>Todos son opcionales: hoy solo la sede de registro y el codigo son
 * obligatorios (ADR-068). No lleva el codigo ni la sede de registro, que el
 * usuario nunca escribe.
 *
 * <p>Lo que si se comprueba es el formato de lo que llega escrito (ADR-072).
 * Los textos se normalizan antes de validarse, de modo que un campo en blanco
 * equivale a no enviarlo.
 *
 * <p>Se usa tal cual como cuerpo de la edicion.
 */
@DocumentoConFormato
public record DatosPersonalesPaciente(
        @Size(max = RestriccionesPaciente.MAX_NOMBRES, message = RestriccionesPaciente.MENSAJE_LARGO)
                String nombres,
        @Size(max = RestriccionesPaciente.MAX_APELLIDOS, message = RestriccionesPaciente.MENSAJE_LARGO)
                String apellidos,
                String dni,
        @Size(max = RestriccionesPaciente.MAX_DOMICILIO, message = RestriccionesPaciente.MENSAJE_LARGO)
                String domicilio,
        @Pattern(
                        regexp = RestriccionesPaciente.PATRON_TELEFONO,
                        message = RestriccionesPaciente.MENSAJE_TELEFONO)
                String telefono,
        @Pattern(
                        regexp = RestriccionesPaciente.PATRON_CELULAR,
                        message = RestriccionesPaciente.MENSAJE_CELULAR)
                String celular,
        @Email(message = RestriccionesPaciente.MENSAJE_EMAIL)
                @Size(max = RestriccionesPaciente.MAX_EMAIL, message = RestriccionesPaciente.MENSAJE_LARGO)
                String email,
        @PastOrPresent(message = RestriccionesPaciente.MENSAJE_FECHA_NACIMIENTO)
                LocalDate fechaNacimiento,
        /** Especialista preferido, opcional y solo informativo (reunion del 2026-09-04); nulo lo quita. */
        Long idEspecialistaPreferido,
        /** DNI o carnet de extranjeria (decision del 2026-12-10); nulo es DNI. */
        TipoDocumento tipoDocumento) {

    public DatosPersonalesPaciente {
        nombres = RestriccionesPaciente.normalizar(nombres);
        apellidos = RestriccionesPaciente.normalizar(apellidos);
        dni = RestriccionesPaciente.normalizarDocumento(dni);
        tipoDocumento = tipoDocumento == null ? TipoDocumento.DNI : tipoDocumento;
        domicilio = RestriccionesPaciente.normalizar(domicilio);
        telefono = RestriccionesPaciente.normalizar(telefono);
        celular = RestriccionesPaciente.normalizarCelular(celular);
        email = RestriccionesPaciente.normalizar(email);
    }

}
