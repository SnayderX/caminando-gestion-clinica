package com.caminando.common.web;

import java.time.Instant;
import java.util.List;

/**
 * Cuerpo uniforme de los errores devueltos por la API.
 *
 * @param instante momento en que se genero la respuesta
 * @param estado codigo HTTP
 * @param codigo identificador estable del error, pensado para el frontend
 * @param mensaje descripcion legible, sin detalles internos
 * @param ruta ruta solicitada
 * @param detalles informacion adicional opcional (por ejemplo, campos invalidos)
 */
public record RespuestaError(
        Instant instante, int estado, String codigo, String mensaje, String ruta, List<String> detalles) {

    public static RespuestaError de(int estado, String codigo, String mensaje, String ruta) {
        return new RespuestaError(Instant.now(), estado, codigo, mensaje, ruta, List.of());
    }

    public static RespuestaError de(
            int estado, String codigo, String mensaje, String ruta, List<String> detalles) {
        return new RespuestaError(Instant.now(), estado, codigo, mensaje, ruta, List.copyOf(detalles));
    }
}
