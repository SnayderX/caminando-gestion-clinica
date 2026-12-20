package com.caminando.historialanterior.web;

import com.caminando.historialanterior.domain.EstadoVisitaAnterior;
import com.caminando.historialanterior.domain.VisitaAnterior;
import com.caminando.sede.web.SedeResumen;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Una visita del sistema anterior tal como la muestra la ficha (ADR-129).
 * Fecha y hora son las de Lima, como se registraron; {@code hora} es nula si
 * la atencion no tenia cita. {@code especialista} es un nombre, no un
 * especialista de Caminando. {@code estadoOriginal} es el texto del sistema
 * anterior, nulo cuando la visita solo tenia atencion.
 */
public record VisitaAnteriorResumen(
        Long id,
        LocalDate fecha,
        LocalTime hora,
        SedeResumen sede,
        String especialista,
        EstadoVisitaAnterior estado,
        String estadoOriginal,
        String procedimiento,
        String observaciones,
        BigDecimal total,
        List<ServicioCobradoAnterior> servicios) {

    public static VisitaAnteriorResumen desde(VisitaAnterior visita) {
        return new VisitaAnteriorResumen(
                visita.getId(),
                visita.getFecha(),
                visita.getHora(),
                SedeResumen.desde(visita.getSede()),
                visita.getEspecialista(),
                visita.getEstado(),
                visita.getEstadoOriginal(),
                visita.getProcedimiento(),
                visita.getObservaciones(),
                visita.getTotal(),
                visita.getServicios().stream().map(ServicioCobradoAnterior::desde).toList());
    }
}
