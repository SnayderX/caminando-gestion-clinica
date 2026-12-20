package com.caminando.caja.web;

import com.caminando.caja.domain.CierreCaja;
import com.caminando.sede.web.SedeResumen;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Una fila del historial de cierres: lo firmado, sin recalcular los pagos. */
public record CierreCajaResumen(
        Long id,
        SedeResumen sede,
        LocalDate fecha,
        BigDecimal efectivoEsperado,
        BigDecimal efectivoContado,
        BigDecimal diferencia,
        BigDecimal totalCobrado,
        String cerradoPor,
        Instant cerradoEn) {

    public static CierreCajaResumen desde(CierreCaja cierre) {
        return new CierreCajaResumen(
                cierre.getId(),
                SedeResumen.desde(cierre.getSede()),
                cierre.getFecha(),
                cierre.getEfectivoEsperado(),
                cierre.getEfectivoContado(),
                cierre.getDiferencia(),
                cierre.getTotalCobrado(),
                cierre.getCerradoPor().getNombreParaMostrar(),
                cierre.getCerradoEn());
    }
}
