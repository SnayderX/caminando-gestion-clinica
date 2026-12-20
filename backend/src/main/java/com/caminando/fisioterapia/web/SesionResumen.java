package com.caminando.fisioterapia.web;

import com.caminando.fisioterapia.domain.SesionTratamiento;

/**
 * La sesion vista desde la atencion (RF-25): a que plan pertenece, que numero
 * hace de cuantas previstas, y su evolucion. Se incrusta en {@code
 * AtencionDetalle} y {@code AtencionResumen}.
 */
public record SesionResumen(Long idPlan, int numero, int sesionesPrevistas, String evolucion) {

    public static SesionResumen desde(SesionTratamiento sesion) {
        return new SesionResumen(
                sesion.getPlan().getId(),
                sesion.getNumero(),
                sesion.getPlan().getSesionesPrevistas(),
                sesion.getEvolucion());
    }
}
