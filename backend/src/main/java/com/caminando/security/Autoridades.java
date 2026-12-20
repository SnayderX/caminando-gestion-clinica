package com.caminando.security;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Traduccion entre los datos persistidos de autorizacion y las authorities de
 * Spring Security.
 *
 * <p>El nombre del rol se normaliza (mayusculas, sin acentos) para que
 * "Recepción" produzca siempre {@code ROLE_RECEPCION}. El codigo de permiso se
 * conserva literal porque es un identificador granular (ADR-048).
 */
public final class Autoridades {

    public static final String PREFIJO_ROL = "ROLE_";
    public static final String PREFIJO_PERMISO = "PERM_";

    private static final Pattern MARCAS_DIACRITICAS = Pattern.compile("\\p{M}");
    private static final Pattern SEPARADORES = Pattern.compile("[^A-Z0-9]+");

    private Autoridades() {
        // Utilidad.
    }

    public static String deRol(String nombreRol) {
        return PREFIJO_ROL + normalizar(nombreRol);
    }

    public static String dePermiso(String codigoPermiso) {
        return PREFIJO_PERMISO + codigoPermiso;
    }

    static String normalizar(String valor) {
        String descompuesto = Normalizer.normalize(valor, Normalizer.Form.NFD);
        String sinAcentos = MARCAS_DIACRITICAS.matcher(descompuesto).replaceAll("");
        return SEPARADORES.matcher(sinAcentos.toUpperCase(Locale.ROOT)).replaceAll("_");
    }
}
