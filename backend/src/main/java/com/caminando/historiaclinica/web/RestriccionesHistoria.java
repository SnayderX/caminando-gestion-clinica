package com.caminando.historiaclinica.web;

/**
 * Limites de los textos libres de la historia clinica. Son topes tecnicos
 * para que un campo no acabe siendo un documento entero, no reglas de
 * negocio: los documentos largos van como documento clinico (RB-19).
 */
public final class RestriccionesHistoria {

    public static final int MAX_TEXTO_CORTO = 200;
    public static final int MAX_TEXTO_LARGO = 2000;

    public static final String MENSAJE_LARGO = "supera los {max} caracteres";

    /** Peso en kilos y estatura en metros (ADR-126); los mismos limites que la base. */
    public static final String PESO_MINIMO = "2";
    public static final String PESO_MAXIMO = "250";
    public static final String ESTATURA_MINIMA = "0.40";
    public static final String ESTATURA_MAXIMA = "2.30";

    public static final String MENSAJE_PESO = "debe estar entre 2 y 250 kg";
    public static final String MENSAJE_PESO_DECIMALES = "admite un solo decimal";
    public static final String MENSAJE_ESTATURA = "debe estar entre 0.40 y 2.30 m";
    public static final String MENSAJE_ESTATURA_DECIMALES = "admite dos decimales";

    private RestriccionesHistoria() {
        // Utilidad.
    }

    /** Recorta y convierte en nulo lo vacio, como en el resto de solicitudes. */
    public static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }
}
