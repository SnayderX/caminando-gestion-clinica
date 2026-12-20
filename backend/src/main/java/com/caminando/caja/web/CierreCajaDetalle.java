package com.caminando.caja.web;

import com.caminando.caja.domain.CierreCaja;
import com.caminando.sede.web.SedeResumen;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Un cierre de caja con lo que se firmo (esperado, contado, diferencia,
 * total) y los totales del dia recalculados de los pagos (ADR-115).
 *
 * @param diferencia contado menos esperado: negativa si falta, positiva si sobra
 */
public record CierreCajaDetalle(
        Long id,
        SedeResumen sede,
        LocalDate fecha,
        BigDecimal efectivoEsperado,
        BigDecimal efectivoContado,
        BigDecimal diferencia,
        BigDecimal totalCobrado,
        String observaciones,
        String cerradoPor,
        Instant cerradoEn,
        TotalesDelDia totales) {

    public static CierreCajaDetalle desde(CierreCaja cierre, TotalesDelDia totales) {
        return new CierreCajaDetalle(
                cierre.getId(),
                SedeResumen.desde(cierre.getSede()),
                cierre.getFecha(),
                cierre.getEfectivoEsperado(),
                cierre.getEfectivoContado(),
                cierre.getDiferencia(),
                cierre.getTotalCobrado(),
                cierre.getObservaciones(),
                cierre.getCerradoPor().getNombreParaMostrar(),
                cierre.getCerradoEn(),
                totales);
    }
}
