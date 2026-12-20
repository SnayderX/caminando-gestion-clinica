package com.caminando.documento.service;

import java.io.InputStream;

/**
 * Abstraccion de almacenamiento de los documentos clinicos (ADR-023).
 *
 * <p>El dominio nunca sabe donde vive el archivo: guarda la referencia opaca
 * que devuelve {@link #guardar} y se la vuelve a entregar a esta interfaz para
 * leerlo o borrarlo. Cambiar de disco local a almacenamiento de objetos es
 * cambiar de implementacion, sin tocar entidades ni esquema.
 */
public interface AlmacenamientoDocumentos {

    /**
     * Guarda el contenido y devuelve la referencia con la que recuperarlo.
     *
     * @param contenido flujo del archivo; el llamante lo cierra
     * @param nombreOriginal nombre con el que se subio, solo para conservar la
     *     extension; nunca se usa como ruta
     */
    String guardar(InputStream contenido, String nombreOriginal);

    /** Abre el contenido previamente guardado. El llamante cierra el flujo. */
    InputStream leer(String referencia);

    /** Borra el contenido. No falla si ya no existe. */
    void eliminar(String referencia);
}
