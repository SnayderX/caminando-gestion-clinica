package com.caminando.paciente.web;

import com.caminando.paciente.domain.TipoDocumento;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Alta de un paciente.
 *
 * <p>La sede de registro es obligatoria y el resto de datos personales son
 * opcionales (ADR-068). El codigo no aparece porque lo genera el sistema
 * (ADR-065).
 *
 * <p>Los datos personales repiten aqui las restricciones de formato de
 * {@link DatosPersonalesPaciente} (ADR-072) porque el cuerpo del alta es plano
 * y no anida ese objeto; ambas listas se apoyan en las mismas constantes de
 * {@link RestriccionesPaciente} para no separarse.
 */
@DocumentoConFormato
public record SolicitudRegistrarPaciente(
        @NotNull(message = "es obligatoria") Long idSedeRegistro,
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
        Long idEspecialistaPreferido,
        /** DNI o carnet de extranjeria (decision del 2026-12-10); nulo es DNI. */
        TipoDocumento tipoDocumento) {

    public SolicitudRegistrarPaciente {
        nombres = RestriccionesPaciente.normalizar(nombres);
        apellidos = RestriccionesPaciente.normalizar(apellidos);
        dni = RestriccionesPaciente.normalizarDocumento(dni);
        tipoDocumento = tipoDocumento == null ? TipoDocumento.DNI : tipoDocumento;
        domicilio = RestriccionesPaciente.normalizar(domicilio);
        telefono = RestriccionesPaciente.normalizar(telefono);
        celular = RestriccionesPaciente.normalizarCelular(celular);
        email = RestriccionesPaciente.normalizar(email);
    }

    public DatosPersonalesPaciente datosPersonales() {
        return new DatosPersonalesPaciente(
                nombres,
                apellidos,
                dni,
                domicilio,
                telefono,
                celular,
                email,
                fechaNacimiento,
                idEspecialistaPreferido,
                tipoDocumento);
    }

}
