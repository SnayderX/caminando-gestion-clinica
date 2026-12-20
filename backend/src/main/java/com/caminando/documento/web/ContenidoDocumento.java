package com.caminando.documento.web;

import java.io.InputStream;

/**
 * Contenido de un documento listo para devolverse al navegador, con los
 * metadatos que necesita la respuesta.
 *
 * @param contenido flujo del archivo; lo cierra quien lo escribe en la respuesta
 */
public record ContenidoDocumento(
        InputStream contenido, String nombreArchivo, String tipoContenido, long tamanoBytes) {}
