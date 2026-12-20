package com.caminando.cita.domain;

/**
 * Estados oficiales de una cita (RB-09), modelados como enumeracion y no como
 * entidad (ADR-030).
 */
public enum EstadoCita {

    /**
     * El especialista tiene disponibilidad abierta para recibir una cita; no
     * hay paciente asignado todavia. No implica una duracion fija ni
     * intervalos predefinidos.
     */
    DISPONIBLE,

    /** Recepcion asigno un paciente a la cita; todavia no se atendio. */
    PENDIENTE,

    /** La cita se atendio; tiene una {@link com.caminando.atencion.domain.Atencion} asociada (ADR-037). */
    ATENDIDO,

    /** La cita se cancelo antes de atenderse. */
    CANCELADO,

    /**
     * El paciente no se presento. No requiere motivo obligatorio, pero admite
     * observacion (RB-11); la inasistencia se maneja aqui, dentro de Cita, sin
     * entidad propia (ADR-031).
     */
    NO_ASISTIO
}
