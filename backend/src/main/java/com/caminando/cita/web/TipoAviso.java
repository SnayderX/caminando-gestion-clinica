package com.caminando.cita.web;

/** Tipo de aviso de la Agenda (RB-13). No se persiste: se calcula al vuelo. */
public enum TipoAviso {
    /** El paciente acumula inasistencias por encima del umbral de Parametros (ADR-112). */
    INASISTENCIAS_RECURRENTES,
    /** El paciente no tiene ningun documento en su historia clinica. */
    SIN_DOCUMENTOS,
    /** Administracion marco al paciente como problematico (reunion del 2026-09-04); el motivo va en su resumen. */
    PROBLEMATICO,
}
