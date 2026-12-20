package com.caminando.historialanterior.domain;

/**
 * Como termino una visita del sistema anterior, ya traducido al cargarla
 * (ADR-129). El estado original queda en {@link VisitaAnterior#getEstadoOriginal()}.
 */
public enum EstadoVisitaAnterior {

    /** Tiene atencion registrada o la cita quedo como atendida. */
    ATENDIDA,

    /**
     * El paciente no vino, o la cita quedo sin cerrar en el sistema anterior
     * (pendiente, confirmada o en atencion) sin ninguna atencion ese dia
     * (decision del 2026-12-08).
     */
    NO_ASISTIO,

    /** La cita se anulo. */
    CANCELADA,

    /** La cita se movio a otro dia en el sistema anterior. */
    REPROGRAMADA
}
