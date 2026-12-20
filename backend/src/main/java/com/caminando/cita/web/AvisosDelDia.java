package com.caminando.cita.web;

import com.caminando.inventario.web.AvisoStock;
import java.util.List;

/**
 * Avisos de la Agenda y de Inicio para una sede: sobre los pacientes con cita
 * hoy (RB-13) y sobre los productos por debajo de su stock minimo (RB-30).
 *
 * <p>{@code umbralInasistencias} y {@code mesesInasistencias} viajan junto a
 * los avisos porque son el umbral que fija el Administrador en Parametros
 * (ADR-112): el frontend los necesita para redactar el aviso, no para decidir
 * cuando mostrarlo.
 * {@code stockBajoMinimo} nunca es nulo.
 *
 * <p>{@code cuotas} y {@code recordatorios} (ADR-125) son de cobranza: solo
 * los reciben Recepcion, Caja y la administracion, nunca nulos.
 * {@code diasAvisoCuota} es el de Parametros, para redactar el aviso.
 */
public record AvisosDelDia(
        List<AvisoPaciente> avisos,
        int umbralInasistencias,
        int mesesInasistencias,
        List<AvisoStock> stockBajoMinimo,
        List<AvisoCuota> cuotas,
        List<AvisoRecordatorio> recordatorios,
        int diasAvisoCuota) {}
