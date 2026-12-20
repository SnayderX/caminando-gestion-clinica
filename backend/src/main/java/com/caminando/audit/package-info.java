/**
 * Registro de auditoría de acciones relevantes, persistido en BD (RF-22,
 * ADR-027, ADR-082). Los módulos lo escriben dentro de su transacción a través
 * de {@code ServicioAuditoria}; el Administrador lo consulta por la API de
 * {@code audit.web} (CU-20, ADR-109).
 */
package com.caminando.audit;
