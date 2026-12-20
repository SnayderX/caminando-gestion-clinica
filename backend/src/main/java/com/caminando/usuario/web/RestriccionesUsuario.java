package com.caminando.usuario.web;

/**
 * Restricciones de formato de la cuenta de usuario (CU-02).
 *
 * <p>Ningun requisito funcional fija un formato para el identificador de
 * acceso ni una politica de contrasena: aqui solo van los minimos tecnicos
 * (no vacio, un largo razonable) para no dejar la cuenta sin credenciales
 * utilizables, sin inventar una regla de negocio que el dominio no pide.
 */
public final class RestriccionesUsuario {

    public static final int MAX_IDENTIFICADOR_ACCESO = 100;
    public static final int MIN_CONTRASENA = 8;
    public static final int MAX_CONTRASENA = 100;
    public static final int MAX_NOMBRES = 100;
    public static final int MAX_APELLIDOS = 100;

    static final String MENSAJE_LARGO = "supera los {max} caracteres";
    static final String MENSAJE_CONTRASENA = "debe tener entre {min} y {max} caracteres";

    private RestriccionesUsuario() {
        // Utilidad.
    }

    /**
     * Recorta el texto y devuelve nulo cuando queda vacio, igual que
     * {@code RestriccionesPaciente.normalizar}: no se distingue entre "sin
     * dato" y "cadena vacia".
     */
    public static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }
}
