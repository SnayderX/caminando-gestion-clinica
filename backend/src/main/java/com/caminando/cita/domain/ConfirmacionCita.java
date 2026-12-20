package com.caminando.cita.domain;

/**
 * Confirmacion de una cita (reunion con el cliente del 2026-09-04).
 *
 * <p>No es un estado de RB-09 sino un dato aparte: la cita sigue {@code
 * PENDIENTE} y se atiende igual, confirmada o no. Toda cita Pendiente nace
 * por confirmar (decision del 2026-12-14; antes solo las de mas de 7 dias).
 * Es nula en las franjas Disponibles y en las Pendientes anteriores a ese
 * cambio, que igual se pueden confirmar.
 */
public enum ConfirmacionCita {
    /** Todavia nadie llamo al paciente. */
    PENDIENTE_CONFIRMACION,
    /** Recepcion o Administracion hablaron con el paciente y va a venir. */
    CONFIRMADO,
    /** Marcado a mano por Recepcion o Administracion: el sistema nunca lo pone solo. */
    NO_CONFIRMADO,
}
