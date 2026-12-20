package com.caminando.historialanterior.web;

import com.caminando.historialanterior.domain.ServicioVisitaAnterior;
import java.math.BigDecimal;

/** Una linea de lo cobrado en una visita del sistema anterior (ADR-129). */
public record ServicioCobradoAnterior(String descripcion, BigDecimal cantidad, BigDecimal precio, BigDecimal importe) {

    public static ServicioCobradoAnterior desde(ServicioVisitaAnterior servicio) {
        return new ServicioCobradoAnterior(
                servicio.getDescripcion(), servicio.getCantidad(), servicio.getPrecio(), servicio.getImporte());
    }
}
