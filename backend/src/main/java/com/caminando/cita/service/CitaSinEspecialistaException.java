package com.caminando.cita.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * La operacion necesita un especialista y la cita no lo tiene (decision del
 * 2026-12-10): una franja libre es siempre de alguien, y una cita sin asignar
 * la toma el especialista que registra la atencion o la asigna Recepcion.
 */
public class CitaSinEspecialistaException extends DatosNoValidosException {

    private CitaSinEspecialistaException(String mensaje) {
        super(CodigosError.CITA_SIN_ESPECIALISTA, mensaje);
    }

    public static CitaSinEspecialistaException franjaSinEspecialista() {
        return new CitaSinEspecialistaException(
                "Una franja libre necesita especialista; sin asignar solo se agenda una cita con paciente.");
    }

    public static CitaSinEspecialistaException solicitadoSinEspecialista() {
        return new CitaSinEspecialistaException(
                "Una cita sin asignar no puede marcar que el paciente pidió a un especialista: elige el especialista.");
    }

    public static CitaSinEspecialistaException atencionSinEspecialista() {
        return new CitaSinEspecialistaException(
                "La cita está sin asignar: asígnale el especialista que la atiende antes de registrar la atención.");
    }
}
