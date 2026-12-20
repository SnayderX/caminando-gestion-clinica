package com.caminando.cita.web;

import com.caminando.cita.domain.CitaCambio;
import com.caminando.especialista.web.EspecialistaResumen;
import java.time.Instant;

/** Una entrada del historial de cambios de la cita (ADR-124). */
public record CitaCambioResumen(
        Long id,
        EspecialistaResumen especialistaAnterior,
        EspecialistaResumen especialistaNuevo,
        Instant inicioAnterior,
        Instant inicioNuevo,
        int duracionAnterior,
        int duracionNueva,
        String motivo,
        String realizadoPor,
        Instant realizadoEn) {

    public static CitaCambioResumen desde(CitaCambio cambio) {
        return new CitaCambioResumen(
                cambio.getId(),
                EspecialistaResumen.desde(cambio.getEspecialistaAnterior()),
                EspecialistaResumen.desde(cambio.getEspecialistaNuevo()),
                cambio.getInicioAnterior(),
                cambio.getInicioNuevo(),
                cambio.getDuracionAnterior(),
                cambio.getDuracionNueva(),
                cambio.getMotivo(),
                cambio.getRealizadoPor().getNombreParaMostrar(),
                cambio.getRealizadoEn());
    }
}
