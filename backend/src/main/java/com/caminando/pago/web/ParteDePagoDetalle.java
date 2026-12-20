package com.caminando.pago.web;

import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.ParteDePago;
import java.math.BigDecimal;
import java.util.List;

/** Lo cobrado con un metodo dentro de un pago (decision del 2026-12-10). */
public record ParteDePagoDetalle(MetodoPago metodo, BigDecimal monto) {

    static List<ParteDePagoDetalle> de(List<ParteDePago> partes) {
        return partes.stream().map(parte -> new ParteDePagoDetalle(parte.getMetodo(), parte.getMonto())).toList();
    }
}
