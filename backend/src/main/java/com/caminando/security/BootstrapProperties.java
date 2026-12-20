package com.caminando.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credenciales del primer Administrador (ADR-058).
 *
 * <p>Se toman de variables de entorno y solo se usan cuando la tabla de
 * usuarios esta vacia. La contrasena nunca se persiste en claro ni se registra
 * en los logs.
 *
 * @param identificadorAcceso identificador de acceso del Administrador inicial
 * @param contrasena contrasena en claro, unicamente para calcular el hash
 */
@ConfigurationProperties(prefix = "caminando.seguridad.bootstrap")
public record BootstrapProperties(String identificadorAcceso, String contrasena) {

    public boolean estaConfigurado() {
        return identificadorAcceso != null
                && !identificadorAcceso.isBlank()
                && contrasena != null
                && !contrasena.isBlank();
    }
}
