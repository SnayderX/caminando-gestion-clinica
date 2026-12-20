package com.caminando.paciente.web;


/**
 * Restricciones de formato de los datos personales del paciente (ADR-072).
 *
 * <p>Viven aqui porque las comparten el alta y la edicion, que son dos cuerpos
 * distintos con los mismos campos ({@link SolicitudRegistrarPaciente} y
 * {@link DatosPersonalesPaciente}). Centralizarlas evita que una de las dos
 * operaciones acepte lo que la otra rechaza.
 *
 * <p>Ninguna restriccion convierte un campo en obligatorio: todos los datos
 * personales siguen siendo opcionales (ADR-068). Las anotaciones de Bean
 * Validation ignoran el valor nulo, y las cadenas en blanco se normalizan a
 * nulo antes de validarse, de modo que un campo vacio nunca falla.
 */
public final class RestriccionesPaciente {


    /** Telefono fijo: solo digitos, entre seis y doce (ADR-072). */
    public static final String PATRON_TELEFONO = "\\d{6,12}";

    /**
     * Celular peruano: nueve digitos que empiezan por 9 (ADR-072); o uno
     * extranjero (pedido de la clinica del 2026-12-14): {@code +}, el codigo
     * de pais y el numero, de 8 a 15 digitos en total (formato E.164).
     */
    public static final String PATRON_CELULAR = "9\\d{8}|\\+[1-9]\\d{7,14}";

    public static final int MAX_NOMBRES = 100;
    public static final int MAX_APELLIDOS = 100;
    public static final int MAX_DOMICILIO = 200;
    public static final int MAX_EMAIL = 150;
    /** Motivo de la marca de paciente problematico (reunion del 2026-09-04): texto libre, pero acotado. */
    public static final int MAX_MOTIVO_PROBLEMATICO = 500;

    static final String MENSAJE_DNI = "debe tener 8 dígitos";
    static final String MENSAJE_CARNET = "el carnet de extranjería debe tener de 9 a 12 letras o dígitos";
    static final String MENSAJE_TELEFONO = "debe tener entre 6 y 12 dígitos";
    static final String MENSAJE_CELULAR =
            "debe tener 9 dígitos y empezar por 9, o si es extranjero empezar por + y el código de país";
    static final String MENSAJE_EMAIL = "no tiene un formato válido";
    static final String MENSAJE_FECHA_NACIMIENTO = "no puede ser posterior a hoy";
    static final String MENSAJE_LARGO = "supera los {max} caracteres";

    private RestriccionesPaciente() {
        // Utilidad.
    }

    /**
     * Recorta el texto y devuelve nulo cuando queda vacio, para no distinguir
     * entre "sin dato" y "cadena vacia" ni hacer fallar por formato a un campo
     * que el usuario dejo en blanco.
     */
    /** El numero del documento, recortado y en mayusculas: el carnet puede llevar letras. */
    public static String normalizarDocumento(String valor) {
        String recortado = normalizar(valor);
        return recortado == null ? null : recortado.toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * El celular sin espacios, guiones ni parentesis, para aceptar
     * «+54 9 11 2345-6789» igual que «+5491123456789».
     */
    public static String normalizarCelular(String valor) {
        String recortado = normalizar(valor);
        return recortado == null ? null : recortado.replaceAll("[\\s\\-()]", "");
    }

    public static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }
}
