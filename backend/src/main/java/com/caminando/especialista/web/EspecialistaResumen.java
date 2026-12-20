package com.caminando.especialista.web;

import com.caminando.especialista.domain.Especialista;

/**
 * Especialista tal como se identifica dentro de otras respuestas, por ejemplo
 * en una {@link com.caminando.cita.web.CitaResumen}.
 *
 * <p>El nombre sale de su usuario, que desde ADR-090 es obligatorio. Antes
 * este record exponia el identificador de acceso y podia venir nulo, de modo
 * que la agenda acababa mostrando "Especialista #3".
 */
public record EspecialistaResumen(Long id, String nombre) {

    /** Nulo si no hay especialista: una cita sin asignar (decision del 2026-12-10). */
    public static EspecialistaResumen desde(Especialista especialista) {
        if (especialista == null) {
            return null;
        }
        return new EspecialistaResumen(especialista.getId(), especialista.getNombre());
    }
}
