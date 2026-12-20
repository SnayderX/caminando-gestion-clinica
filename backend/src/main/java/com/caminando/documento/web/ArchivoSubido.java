package com.caminando.documento.web;

import java.io.InputStream;

/**
 * Archivo recibido en la subida, ya desligado de la peticion HTTP.
 *
 * <p>Existe para que el servicio no dependa del tipo multipart de Spring: lo
 * que necesita del archivo son su nombre, su formato, su tamano y su contenido.
 *
 * @param contenido flujo del archivo; lo cierra el servicio al guardarlo
 */
public record ArchivoSubido(
        String nombreArchivo, String tipoContenido, long tamanoBytes, InputStream contenido) {}
