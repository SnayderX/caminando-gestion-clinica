package com.caminando.config;

import java.time.ZoneId;

/**
 * Identidad de la clinica para el membrete de la receta (RF-16, ADR-101).
 *
 * <p>El nombre legal lo confirma el cliente: sale de una variable de entorno
 * con el nombre conocido por defecto. La zona horaria fecha la receta con la
 * hora local de la clinica, no con la del servidor.
 *
 * @param nombre nombre que encabeza el membrete
 * @param zonaHoraria zona con la que se fecha la receta, por ejemplo {@code America/Lima}
 */
@org.springframework.boot.context.properties.ConfigurationProperties(prefix = "caminando.clinica")
public record ClinicaProperties(String nombre, String zonaHoraria) {

    public ZoneId zona() {
        return ZoneId.of(zonaHoraria);
    }
}
