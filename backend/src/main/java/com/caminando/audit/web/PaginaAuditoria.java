package com.caminando.audit.web;

import java.util.List;

/** Pagina del registro de auditoria, de la accion mas reciente a la mas antigua. */
public record PaginaAuditoria(
        List<RegistroAuditoriaResumen> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}
