package com.caminando.atencion.web;

/**
 * La sesion de un paquete que consumio un procedimiento de la atencion
 * («Sesion 2 de 4» de ese procedimiento del paquete, ADR-125). Sin importes:
 * la ve tambien el Especialista.
 */
public record SesionDePaquete(Long idPaquete, String nombre, Integer numero, int sesiones) {}
