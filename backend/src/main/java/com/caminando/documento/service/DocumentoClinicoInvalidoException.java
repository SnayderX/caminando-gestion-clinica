package com.caminando.documento.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;
import com.caminando.documento.web.RestriccionesDocumentoClinico;

/** El archivo subido no cumple el formato o el tamano admitidos. */
public class DocumentoClinicoInvalidoException extends DatosNoValidosException {

    private DocumentoClinicoInvalidoException(String mensaje) {
        super(CodigosError.DOCUMENTO_INVALIDO, mensaje);
    }

    /** Las recetas las genera el sistema desde la atencion (ADR-101); no se suben a mano. */
    public static DocumentoClinicoInvalidoException porTipoReservado(
            com.caminando.documento.domain.TipoDocumentoClinico tipo) {
        return new DocumentoClinicoInvalidoException(
                "El tipo " + tipo + " lo genera el sistema desde la atención; no se puede subir.");
    }

    /** Una foto de atencion solo puede colgar de una atencion del mismo paciente (ADR-097). */
    public static DocumentoClinicoInvalidoException atencionDeOtroPaciente(Long idAtencion) {
        return new DocumentoClinicoInvalidoException("La atención " + idAtencion + " no es de este paciente.");
    }

    public static DocumentoClinicoInvalidoException porFormato(String tipoContenido) {
        return new DocumentoClinicoInvalidoException(
                "El formato " + tipoContenido + " no se admite. Formatos permitidos: "
                        + RestriccionesDocumentoClinico.formatosAdmitidos() + ".");
    }

    public static DocumentoClinicoInvalidoException porTamano() {
        return new DocumentoClinicoInvalidoException(
                "El archivo supera el tamaño máximo de "
                        + RestriccionesDocumentoClinico.MAX_BYTES / (1024 * 1024) + " MB.");
    }

    public static DocumentoClinicoInvalidoException porArchivoVacio() {
        return new DocumentoClinicoInvalidoException("El archivo está vacío.");
    }
}
