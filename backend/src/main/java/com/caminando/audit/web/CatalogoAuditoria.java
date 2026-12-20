package com.caminando.audit.web;

import java.util.List;

/**
 * Valores distintos que existen hoy en el registro, para los filtros de la
 * pantalla. Se leen del propio registro y no de un enum: cada modulo declara
 * sus acciones como constantes propias (ADR-082) y no hay una lista central.
 */
public record CatalogoAuditoria(List<String> acciones, List<String> tiposRecurso) {}
