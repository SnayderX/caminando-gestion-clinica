package com.caminando.inventario.web;

import java.util.List;

/** Pagina del historial de movimientos de una sede. */
public record PaginaMovimientos(
        List<MovimientoDetalle> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}
