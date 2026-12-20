package com.caminando.caja.web;

import com.caminando.sede.web.SedeResumen;
import java.time.LocalDate;

/**
 * La caja de un dia en una sede: los totales recalculados de los pagos y, si
 * ya se cerro, el cierre firmado. {@code cierre} es nulo mientras el dia
 * sigue abierto (ADR-115).
 */
public record ResumenCajaDia(SedeResumen sede, LocalDate fecha, boolean cerrado, CierreCajaDetalle cierre, TotalesDelDia totales) {}
