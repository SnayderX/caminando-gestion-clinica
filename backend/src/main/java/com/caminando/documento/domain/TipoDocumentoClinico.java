package com.caminando.documento.domain;

/**
 * Categoria clinica del documento (ADR-034).
 *
 * <p>Son los tipos confirmados en la nota de dominio "Examenes y Documentos"
 * (RF-14, RF-15). No describe el formato del archivo: ese se deduce del propio
 * archivo y se guarda como tipo de contenido.
 */
public enum TipoDocumentoClinico {

    /** Examen o informe del paciente. */
    EXAMEN,

    /** Fotografia clinica. No es una entidad aparte (ADR-034). */
    FOTOGRAFIA,

    /** Historia o documentacion anterior, previa al sistema. */
    HISTORIA_ANTERIOR,

    /**
     * Receta emitida desde la atencion (Fase 2, RF-16, ADR-101). La genera el
     * sistema: no se sube a mano y no se elimina (RB-33).
     */
    RECETA
}
