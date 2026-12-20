package com.caminando.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limite de peticiones por direccion IP (ADR-137): frena a un
 * programa que inunde la API sin estorbar el uso normal de una sede, cuyas
 * computadoras suelen salir a internet por una sola IP.
 *
 * @param habilitado si el limite se aplica (las pruebas automatizadas lo apagan)
 * @param inicioSesionPorMinuto intentos de inicio de sesion por IP y minuto
 * @param generalPorMinuto peticiones a la API por IP y minuto, inicio de sesion incluido
 */
@ConfigurationProperties(prefix = "caminando.seguridad.limite-peticiones")
public record LimitePeticionesProperties(Boolean habilitado, Integer inicioSesionPorMinuto, Integer generalPorMinuto) {

    public LimitePeticionesProperties {
        habilitado = habilitado == null || habilitado;
        inicioSesionPorMinuto = inicioSesionPorMinuto == null ? 10 : inicioSesionPorMinuto;
        generalPorMinuto = generalPorMinuto == null ? 600 : generalPorMinuto;
        if (inicioSesionPorMinuto < 1 || generalPorMinuto < 1) {
            throw new IllegalArgumentException("Los limites de peticiones deben ser mayores que cero.");
        }
    }
}
