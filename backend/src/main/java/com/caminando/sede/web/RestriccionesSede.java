package com.caminando.sede.web;

import java.util.Locale;

/**
 * Restricciones de formato de la sede (CU-03). El codigo se escribe en
 * mayusculas y sin espacios porque forma el codigo de paciente (RB-14, ADR-065:
 * {@code AM-000142}); los demas campos solo tienen un largo razonable.
 */
public final class RestriccionesSede {

    public static final int MIN_CODIGO = 2;
    public static final int MAX_CODIGO = 5;
    public static final int MAX_NOMBRE = 100;
    public static final int MAX_DIRECCION = 200;
    public static final int MAX_TELEFONO = 30;
    static final String PATRON_CODIGO = "[A-Z0-9]+";
    static final String MENSAJE_LARGO = "supera los {max} caracteres";
    static final String MENSAJE_CODIGO = "debe tener entre {min} y {max} caracteres";
    static final String MENSAJE_PATRON_CODIGO = "solo admite letras mayúsculas y números";

    private RestriccionesSede() {
        // Utilidad.
    }

    /** Recorta el texto y devuelve nulo cuando queda vacio. */
    public static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }

    /** El codigo se guarda en mayusculas: {@code am} y {@code AM} son la misma sede. */
    public static String normalizarCodigo(String valor) {
        String normalizado = normalizar(valor);
        return normalizado == null ? null : normalizado.toUpperCase(Locale.ROOT);
    }
}
