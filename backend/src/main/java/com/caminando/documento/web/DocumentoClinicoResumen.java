package com.caminando.documento.web;

import com.caminando.documento.domain.TipoDocumentoClinico;
import java.time.Instant;

/**
 * Documento clinico tal como aparece en el listado de la historia. No incluye
 * el contenido: este se descarga por su propia ruta. {@code idAtencion} es la
 * atencion a la que pertenece, si es una foto de atencion (ADR-097).
 */
public record DocumentoClinicoResumen(
        Long id,
        TipoDocumentoClinico tipo,
        String nombreArchivo,
        String tipoContenido,
        long tamanoBytes,
        Instant subidoEn,
        Long idAtencion) {}
