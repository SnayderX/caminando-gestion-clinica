package com.caminando.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Origenes autorizados a consumir la API desde el navegador.
 *
 * <p>Se configuran por entorno mediante variable de entorno: el frontend de
 * desarrollo y el desplegado no comparten origen.
 *
 * @param origenesPermitidos lista de origenes exactos (esquema, host y puerto)
 */
@ConfigurationProperties(prefix = "caminando.seguridad.cors")
public record CorsProperties(List<String> origenesPermitidos) {

    public CorsProperties {
        origenesPermitidos = origenesPermitidos == null ? List.of() : List.copyOf(origenesPermitidos);
    }
}
