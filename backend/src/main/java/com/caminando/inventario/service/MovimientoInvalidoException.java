package com.caminando.inventario.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;
import com.caminando.inventario.domain.TipoMovimiento;

/** El movimiento pedido no es admisible tal como viene. */
public class MovimientoInvalidoException extends DatosNoValidosException {

    private MovimientoInvalidoException(String mensaje) {
        super(CodigosError.MOVIMIENTO_INVALIDO, mensaje);
    }

    public static MovimientoInvalidoException tipoNoManual(TipoMovimiento tipo) {
        return new MovimientoInvalidoException(
                "El movimiento " + tipo.etiqueta() + " lo produce el sistema; no se registra a mano.");
    }

    public static MovimientoInvalidoException cantidadNoPositiva() {
        return new MovimientoInvalidoException("La cantidad debe ser mayor que cero.");
    }

    public static MovimientoInvalidoException sinDiferencia() {
        return new MovimientoInvalidoException("La cantidad contada coincide con la registrada; no hay nada que ajustar.");
    }

    public static MovimientoInvalidoException mismaSede() {
        return new MovimientoInvalidoException("Un traslado necesita dos sedes distintas.");
    }
}
