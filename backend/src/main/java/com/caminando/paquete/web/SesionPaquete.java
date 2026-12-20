package com.caminando.paquete.web;

import java.time.Instant;

/** Una sesion usada del paquete: la cita en que se atendio, en cualquier sede (ADR-125). */
public record SesionPaquete(int numero, Long idCita, Instant fecha, String sede, String procedimiento) {}
