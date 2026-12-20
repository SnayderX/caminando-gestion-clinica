package com.caminando.documento.mapper;

import com.caminando.documento.domain.DocumentoClinico;
import com.caminando.documento.web.DocumentoClinicoResumen;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad DocumentoClinico y los objetos de la API. */
@Component
public class DocumentoClinicoMapper {

    public DocumentoClinicoResumen aResumen(DocumentoClinico documento) {
        return new DocumentoClinicoResumen(
                documento.getId(),
                documento.getTipo(),
                documento.getNombreArchivo(),
                documento.getTipoContenido(),
                documento.getTamanoBytes(),
                documento.getCreatedAt(),
                documento.getAtencion() == null ? null : documento.getAtencion().getId());
    }
}
