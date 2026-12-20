package com.caminando.atencion.web;

import java.math.BigDecimal;

/**
 * Un procedimiento de la atencion con el precio congelado al registrarla
 * (ADR-103). Si lo cubre un paquete (ADR-125), {@code paquete} dice que
 * sesion consumio y el precio no suma al importe de la cita.
 */
public record ProcedimientoRealizadoDetalle(Long id, String nombre, BigDecimal precio, SesionDePaquete paquete) {}
