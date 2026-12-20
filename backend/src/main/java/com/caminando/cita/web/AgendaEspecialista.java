package com.caminando.cita.web;

import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.sede.web.SedeResumen;
import java.util.List;

/**
 * Agenda de un especialista en un rango, en todas sus sedes (RB-05), para
 * que Recepcion vea donde esta ocupado antes de reprogramarle una cita
 * (reunion con el cliente del 2026-09-04). {@code sedes} son todas en las que
 * trabaja, tenga o no citas ese dia.
 */
public record AgendaEspecialista(
        EspecialistaResumen especialista, List<SedeResumen> sedes, List<OcupacionEspecialista> citas) {}
