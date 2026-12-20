package com.caminando.paquete.web;

import com.caminando.paquete.domain.Paquete;
import java.math.BigDecimal;
import java.util.List;

/** Paquete del catalogo (ADR-125), con uno o varios procedimientos (decision del 2026-12-10). */
public record PaqueteDetalle(
        Long id,
        String nombre,
        List<ProcedimientoDelPaqueteDetalle> procedimientos,
        /** Total: la suma de las de sus procedimientos. */
        int sesiones,
        BigDecimal precio,
        int numeroCuotas,
        boolean activo) {

    public static PaqueteDetalle desde(Paquete paquete) {
        return new PaqueteDetalle(
                paquete.getId(),
                paquete.getNombre(),
                paquete.getProcedimientos().stream()
                        .map(uno -> ProcedimientoDelPaqueteDetalle.desde(uno, null))
                        .toList(),
                paquete.getSesiones(),
                paquete.getPrecio(),
                paquete.getNumeroCuotas(),
                paquete.isActivo());
    }
}
