package com.caminando.historiaclinica.web;

import com.caminando.historiaclinica.domain.AlteracionPie;
import com.caminando.historiaclinica.domain.EstadoPulsos;
import com.caminando.historiaclinica.domain.RiesgoPieDiabetico;
import com.caminando.historiaclinica.domain.Sensibilidad;
import com.caminando.historiaclinica.domain.TipoPie;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Alta o edicion de la ficha de evaluacion inicial (RF-24, CU-18). Es la
 * ficha completa: la primera vez la crea, las siguientes la reemplazan. Solo
 * la fecha es obligatoria; el riesgo de pie diabetico cae a "no aplica".
 */
public record SolicitudGuardarEvaluacionPodologica(
        @NotNull(message = "es obligatoria") LocalDate fecha,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String motivoConsulta,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String calzadoHabitual,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String actividad,
        @Valid PieSolicitud derecho,
        @Valid PieSolicitud izquierdo,
        RiesgoPieDiabetico riesgoPieDiabetico,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String pielUnas,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String marcha,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String diagnosticoInicial,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String planInicial) {

    public SolicitudGuardarEvaluacionPodologica {
        motivoConsulta = RestriccionesHistoria.normalizar(motivoConsulta);
        calzadoHabitual = RestriccionesHistoria.normalizar(calzadoHabitual);
        actividad = RestriccionesHistoria.normalizar(actividad);
        derecho = derecho == null ? PieSolicitud.vacio() : derecho;
        izquierdo = izquierdo == null ? PieSolicitud.vacio() : izquierdo;
        riesgoPieDiabetico = riesgoPieDiabetico == null ? RiesgoPieDiabetico.NO_APLICA : riesgoPieDiabetico;
        pielUnas = RestriccionesHistoria.normalizar(pielUnas);
        marcha = RestriccionesHistoria.normalizar(marcha);
        diagnosticoInicial = RestriccionesHistoria.normalizar(diagnosticoInicial);
        planInicial = RestriccionesHistoria.normalizar(planInicial);
    }

    /** Lo explorado en un pie; todo opcional. */
    public record PieSolicitud(
            TipoPie tipoPie,
            List<AlteracionPie> alteraciones,
            @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                    String alteracionOtra,
            EstadoPulsos pulsos,
            Sensibilidad sensibilidad) {

        public PieSolicitud {
            alteraciones = alteraciones == null ? List.of() : List.copyOf(alteraciones);
            alteracionOtra = RestriccionesHistoria.normalizar(alteracionOtra);
        }

        static PieSolicitud vacio() {
            return new PieSolicitud(null, List.of(), null, null, null);
        }
    }
}
