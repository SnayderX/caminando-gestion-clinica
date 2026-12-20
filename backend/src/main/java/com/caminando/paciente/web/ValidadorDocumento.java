package com.caminando.paciente.web;

import com.caminando.paciente.domain.TipoDocumento;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Comprueba {@link DocumentoConFormato} sobre el alta y la edicion del paciente. */
public class ValidadorDocumento implements ConstraintValidator<DocumentoConFormato, Object> {

    @Override
    public boolean isValid(Object valor, ConstraintValidatorContext contexto) {
        TipoDocumento tipo;
        String numero;
        if (valor instanceof SolicitudRegistrarPaciente solicitud) {
            tipo = solicitud.tipoDocumento();
            numero = solicitud.dni();
        } else if (valor instanceof DatosPersonalesPaciente datos) {
            tipo = datos.tipoDocumento();
            numero = datos.dni();
        } else {
            return true;
        }
        if (numero == null || tipo.admite(numero)) {
            return true;
        }
        contexto.disableDefaultConstraintViolation();
        contexto.buildConstraintViolationWithTemplate(
                        tipo == TipoDocumento.DNI
                                ? RestriccionesPaciente.MENSAJE_DNI
                                : RestriccionesPaciente.MENSAJE_CARNET)
                .addPropertyNode("dni")
                .addConstraintViolation();
        return false;
    }
}
