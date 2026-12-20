package com.caminando.historiaclinica.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Actualizacion completa del bloque de antecedentes (RF-24, CU-18). Se
 * reemplaza entero: las listas que no vienen se vacian, los textos en
 * blanco viajan como nulo, y un peso o una estatura que no vienen se borran.
 *
 * <p>Peso en kilos con un decimal y estatura en metros con dos (ADR-126).
 */
public record SolicitudActualizarAntecedentes(
        List<String> codigosCondiciones,
        List<String> codigosAlergias,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String alergiaOtra,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String medicacionActual,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String antecedentesOtros,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String observaciones,
        @DecimalMin(value = RestriccionesHistoria.PESO_MINIMO, message = RestriccionesHistoria.MENSAJE_PESO)
                @DecimalMax(value = RestriccionesHistoria.PESO_MAXIMO, message = RestriccionesHistoria.MENSAJE_PESO)
                @Digits(integer = 3, fraction = 1, message = RestriccionesHistoria.MENSAJE_PESO_DECIMALES)
                BigDecimal peso,
        @DecimalMin(value = RestriccionesHistoria.ESTATURA_MINIMA, message = RestriccionesHistoria.MENSAJE_ESTATURA)
                @DecimalMax(value = RestriccionesHistoria.ESTATURA_MAXIMA, message = RestriccionesHistoria.MENSAJE_ESTATURA)
                @Digits(integer = 1, fraction = 2, message = RestriccionesHistoria.MENSAJE_ESTATURA_DECIMALES)
                BigDecimal estatura) {

    public SolicitudActualizarAntecedentes {
        codigosCondiciones = codigosCondiciones == null ? List.of() : List.copyOf(codigosCondiciones);
        codigosAlergias = codigosAlergias == null ? List.of() : List.copyOf(codigosAlergias);
        alergiaOtra = RestriccionesHistoria.normalizar(alergiaOtra);
        medicacionActual = RestriccionesHistoria.normalizar(medicacionActual);
        antecedentesOtros = RestriccionesHistoria.normalizar(antecedentesOtros);
        observaciones = RestriccionesHistoria.normalizar(observaciones);
    }
}
