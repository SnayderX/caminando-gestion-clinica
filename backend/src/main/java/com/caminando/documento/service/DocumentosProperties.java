package com.caminando.documento.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracion del almacenamiento de documentos clinicos.
 *
 * <p>La carpeta raiz se define por variable de entorno y queda fuera del
 * repositorio (RNF-08): los documentos clinicos no se versionan.
 *
 * @param raiz carpeta donde se guardan los archivos
 */
@ConfigurationProperties(prefix = "caminando.documentos")
public record DocumentosProperties(String raiz) {}
