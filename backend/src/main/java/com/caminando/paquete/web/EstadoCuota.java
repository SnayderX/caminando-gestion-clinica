package com.caminando.paquete.web;

/** Situacion de una cuota, deducida de su pago y su vencimiento (ADR-125). No se persiste. */
public enum EstadoCuota {
    PAGADA,
    /** Sin pago vigente y su vencimiento ya paso. Solo avisa: no bloquea nada. */
    VENCIDA,
    /** Sin pago vigente y vence dentro de los dias de aviso de Parametros. */
    POR_VENCER,
    PENDIENTE
}
