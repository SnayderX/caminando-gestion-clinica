package com.caminando.documento.service;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registra la configuracion del almacenamiento de documentos clinicos. Vive en
 * este modulo y no en la configuracion de seguridad, que no tiene nada que ver
 * con los archivos.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DocumentosProperties.class)
public class DocumentosConfig {}
