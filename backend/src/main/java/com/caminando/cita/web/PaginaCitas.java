package com.caminando.cita.web;

import java.util.List;

/** Pagina de resultados de la agenda o del listado de citas propias. */
public record PaginaCitas(
        List<CitaResumen> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}
