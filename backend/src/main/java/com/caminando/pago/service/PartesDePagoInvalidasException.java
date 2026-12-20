package com.caminando.pago.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;
import com.caminando.pago.domain.MetodoPago;
import java.math.BigDecimal;

/**
 * El pago dividido entre metodos no cuadra (decision del 2026-12-10): las
 * partes no suman lo que se cobra, repiten metodo o les falta el monto.
 */
public class PartesDePagoInvalidasException extends DatosNoValidosException {

    private PartesDePagoInvalidasException(String mensaje) {
        super(CodigosError.PARTES_DE_PAGO_INVALIDAS, mensaje);
    }

    public static PartesDePagoInvalidasException ninguna() {
        return new PartesDePagoInvalidasException("Indica el método de pago.");
    }

    public static PartesDePagoInvalidasException noCuadran(BigDecimal suma, BigDecimal aCobrar) {
        return new PartesDePagoInvalidasException(
                "Las partes suman S/ " + suma + " y el cobro es de S/ " + aCobrar + ".");
    }

    public static PartesDePagoInvalidasException metodoRepetido(MetodoPago metodo) {
        return new PartesDePagoInvalidasException(
                "El método " + metodo.etiqueta() + " está más de una vez: junta sus montos en una parte.");
    }

    public static PartesDePagoInvalidasException sinMonto() {
        return new PartesDePagoInvalidasException("Cada parte del pago necesita su monto, mayor que cero.");
    }

    /** Cada parte, S/ 1.00 o mas y en decimos: 1.10, 1.20 (decision del 2026-12-12). */
    public static PartesDePagoInvalidasException montoInvalido(BigDecimal monto) {
        return new PartesDePagoInvalidasException(
                "La parte de S/ " + monto.toPlainString()
                        + " no vale: cada parte es de S/ 1.00 o más, en décimos (1.10, 1.20, 1.30…).");
    }
}
