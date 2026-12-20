package com.caminando.cita.web;

import java.util.List;

/**
 * Recuento de citas del dia por estado, para los indicadores de Inicio.
 *
 * <p>Se resuelve en el backend sobre todas las citas del dia (no sobre una
 * pagina ya cargada, a diferencia del recuento que calcula la agenda en el
 * cliente). Un estado sin ninguna cita ese dia no aparece en {@code
 * porEstado}.
 */
public record ResumenCitasDelDia(List<ConteoEstadoCita> porEstado) {}
