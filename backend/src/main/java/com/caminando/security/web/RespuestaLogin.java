package com.caminando.security.web;

import com.caminando.security.ServicioAutenticacion;
import java.time.Instant;

/**
 * Token de acceso emitido tras un login correcto, junto con el contexto del
 * usuario autenticado.
 */
public record RespuestaLogin(
        String token, String tipo, Instant expiraEn, long duracionSegundos, UsuarioSesion usuario) {

    private static final String TIPO_BEARER = "Bearer";

    public static RespuestaLogin desde(ServicioAutenticacion.ResultadoLogin resultado) {
        return new RespuestaLogin(
                resultado.token().token(),
                TIPO_BEARER,
                resultado.token().expiraEn(),
                resultado.token().duracionSegundos(),
                UsuarioSesion.desde(resultado.usuario()));
    }
}
