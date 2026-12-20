package com.caminando.documento.web;

import java.util.Locale;
import java.util.Map;

/**
 * Restricciones de los archivos que se admiten como documento clinico.
 *
 * <p>Se comprueban en el backend, que es la autoridad, y se adelantan en el
 * formulario. Los formatos cubren los tipos confirmados en la nota de dominio
 * "Examenes y Documentos": PDF para informes escaneados e imagenes para
 * fotografias clinicas (RF-14, RF-15).
 */
public final class RestriccionesDocumentoClinico {

    /** Tope por archivo. */
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    /**
     * Formatos admitidos y la extension con la que se guardan. Se compara por
     * tipo de contenido y no por extension, que el usuario puede cambiar.
     */
    private static final Map<String, String> FORMATOS = Map.of(
            "application/pdf", "pdf",
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private RestriccionesDocumentoClinico() {
        // Utilidad.
    }

    public static boolean formatoAdmitido(String tipoContenido) {
        return tipoContenido != null && FORMATOS.containsKey(normalizar(tipoContenido));
    }

    public static boolean tamanoAdmitido(long bytes) {
        return bytes > 0 && bytes <= MAX_BYTES;
    }

    /** Tipo de contenido en su forma canonica, sin parametros ni mayusculas. */
    public static String normalizar(String tipoContenido) {
        if (tipoContenido == null) {
            return null;
        }
        int puntoYComa = tipoContenido.indexOf(';');
        String base = puntoYComa < 0 ? tipoContenido : tipoContenido.substring(0, puntoYComa);
        return base.trim().toLowerCase(Locale.ROOT);
    }

    /** Formatos admitidos, para el mensaje de error y para el formulario. */
    public static String formatosAdmitidos() {
        return String.join(", ", FORMATOS.values().stream().sorted().toList());
    }
}
