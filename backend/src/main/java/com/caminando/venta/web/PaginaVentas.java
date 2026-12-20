package com.caminando.venta.web;

import java.util.List;

/** Pagina del listado de ventas de una sede. */
public record PaginaVentas(
        List<VentaResumen> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}
