package com.caminando.paciente.web;

import java.util.List;

/**
 * Pagina de resultados de la busqueda de pacientes (ADR-069).
 *
 * <p>Es una forma propia y estable: no se expone el JSON de {@code Page} de
 * Spring Data, cuyo formato depende de la version de la libreria.
 */
public record PaginaPacientes(
        List<PacienteResumen> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}
