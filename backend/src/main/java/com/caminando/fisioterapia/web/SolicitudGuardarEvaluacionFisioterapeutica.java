package com.caminando.fisioterapia.web;

import com.caminando.historiaclinica.web.RestriccionesHistoria;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Alta o edicion de la ficha de evaluacion fisioterapeutica inicial (RF-25).
 * Es la ficha completa: la primera vez la crea, las siguientes la reemplazan.
 * Solo la fecha es obligatoria. Los topes de texto son los de la historia.
 */
public record SolicitudGuardarEvaluacionFisioterapeutica(
        @NotNull(message = "es obligatoria") LocalDate fecha,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String motivo,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String zonaAfectada,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String inicioEvolucion,
        @Min(value = 0, message = "va de 0 a 10") @Max(value = 10, message = "va de 0 a 10") Integer dolor,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String rangoMovimiento,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String fuerzaMuscular,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String pruebasFuncionales,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String objetivo,
        @Positive(message = "debe ser mayor que cero") Integer sesionesPrevistas) {

    public SolicitudGuardarEvaluacionFisioterapeutica {
        motivo = RestriccionesHistoria.normalizar(motivo);
        zonaAfectada = RestriccionesHistoria.normalizar(zonaAfectada);
        inicioEvolucion = RestriccionesHistoria.normalizar(inicioEvolucion);
        rangoMovimiento = RestriccionesHistoria.normalizar(rangoMovimiento);
        fuerzaMuscular = RestriccionesHistoria.normalizar(fuerzaMuscular);
        pruebasFuncionales = RestriccionesHistoria.normalizar(pruebasFuncionales);
        objetivo = RestriccionesHistoria.normalizar(objetivo);
    }
}
