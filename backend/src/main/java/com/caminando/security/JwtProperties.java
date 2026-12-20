package com.caminando.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametros de emision y validacion del JWT (ADR-026).
 *
 * <p>El secreto se toma de una variable de entorno (RNF-08) y nunca se versiona.
 * La firma es simetrica HS256, por lo que el secreto debe tener al menos 32
 * bytes; se valida al arrancar para fallar de inmediato ante una configuracion
 * insegura.
 *
 * @param secreto clave simetrica utilizada para firmar y verificar el token
 * @param emisor valor del claim {@code iss}
 * @param duracion validez del token desde su emision
 */
@ConfigurationProperties(prefix = "caminando.seguridad.jwt")
public record JwtProperties(String secreto, String emisor, Duration duracion) {

    /** Longitud minima exigida por HS256. */
    public static final int LONGITUD_MINIMA_SECRETO = 32;

    private static final String EMISOR_POR_DEFECTO = "caminando";
    private static final Duration DURACION_POR_DEFECTO = Duration.ofHours(8);

    public JwtProperties {
        if (secreto == null || secreto.getBytes(StandardCharsets.UTF_8).length < LONGITUD_MINIMA_SECRETO) {
            throw new IllegalStateException(
                    "caminando.seguridad.jwt.secreto debe definirse con al menos "
                            + LONGITUD_MINIMA_SECRETO
                            + " bytes; configurelo mediante variable de entorno.");
        }
        if (emisor == null || emisor.isBlank()) {
            emisor = EMISOR_POR_DEFECTO;
        }
        if (duracion == null || duracion.isZero() || duracion.isNegative()) {
            duracion = DURACION_POR_DEFECTO;
        }
    }
}
