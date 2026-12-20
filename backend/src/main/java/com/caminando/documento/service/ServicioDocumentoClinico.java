package com.caminando.documento.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.repository.AtencionRepository;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.documento.domain.DocumentoClinico;
import com.caminando.documento.domain.TipoDocumentoClinico;
import com.caminando.documento.mapper.DocumentoClinicoMapper;
import com.caminando.documento.repository.DocumentoClinicoRepository;
import com.caminando.documento.web.ArchivoSubido;
import com.caminando.documento.web.ContenidoDocumento;
import com.caminando.documento.web.DocumentoClinicoResumen;
import com.caminando.documento.web.RestriccionesDocumentoClinico;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.historiaclinica.service.ServicioHistoriaClinica;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Documentos clinicos de la historia del paciente (RF-14, RF-15, RB-19,
 * ADR-044).
 *
 * <p>El contenido se delega en la abstraccion de almacenamiento (ADR-023): aqui
 * solo se guardan los metadatos y la referencia que aquella devuelve.
 *
 * <p>La regla por rol (RF-21, ADR-117) se declara en
 * {@code DocumentoClinicoController}; aqui no se restringe por sede (RB-06,
 * RB-23, ADR-066).
 */
@Service
public class ServicioDocumentoClinico {

    /** Tipo de recurso con el que las eliminaciones figuran en la auditoria. */
    private static final String RECURSO = "DOCUMENTO_CLINICO";

    private static final String ACCION_ELIMINAR = "DOCUMENTO_CLINICO_ELIMINADO";

    private final DocumentoClinicoRepository documentos;
    private final ServicioHistoriaClinica historias;
    private final AlmacenamientoDocumentos almacenamiento;
    private final DocumentoClinicoMapper mapper;
    private final ServicioAuditoria auditoria;
    private final AtencionRepository atenciones;

    public ServicioDocumentoClinico(
            DocumentoClinicoRepository documentos,
            ServicioHistoriaClinica historias,
            AlmacenamientoDocumentos almacenamiento,
            DocumentoClinicoMapper mapper,
            ServicioAuditoria auditoria,
            AtencionRepository atenciones) {
        this.documentos = documentos;
        this.historias = historias;
        this.almacenamiento = almacenamiento;
        this.mapper = mapper;
        this.auditoria = auditoria;
        this.atenciones = atenciones;
    }

    /**
     * Sube un documento a la historia del paciente.
     *
     * <p>El formato y el tamano se comprueban aqui, que es la autoridad, antes
     * de tocar el almacenamiento. El archivo se guarda primero y la fila
     * despues: si la transaccion no confirma, el archivo queda huerfano en
     * disco, que es preferible a una fila que apunte a un archivo inexistente.
     */
    @Transactional
    public DocumentoClinicoResumen subir(
            Long idPaciente, TipoDocumentoClinico tipo, ArchivoSubido archivo, Long idAtencion) {
        if (tipo == TipoDocumentoClinico.RECETA) {
            throw DocumentoClinicoInvalidoException.porTipoReservado(tipo);
        }
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        String tipoContenido = exigirArchivoAdmisible(archivo);
        Atencion atencion = idAtencion == null ? null : atencionDelPaciente(idAtencion, idPaciente);

        String referencia = almacenamiento.guardar(archivo.contenido(), archivo.nombreArchivo());
        DocumentoClinico documento = new DocumentoClinico(
                historia,
                tipo,
                archivo.nombreArchivo(),
                tipoContenido,
                archivo.tamanoBytes(),
                referencia);
        documento.setAtencion(atencion);
        return mapper.aResumen(documentos.save(documento));
    }

    /**
     * Una foto de atencion (ADR-097) solo puede colgar de una atencion del
     * mismo paciente: la ruta trae al paciente y el parametro a la atencion, y
     * no se confia en que coincidan.
     */
    private Atencion atencionDelPaciente(Long idAtencion, Long idPaciente) {
        return atenciones.findConCitaById(idAtencion)
                .filter(atencion -> atencion.getCita().getPaciente() != null
                        && atencion.getCita().getPaciente().getId().equals(idPaciente))
                .orElseThrow(() -> DocumentoClinicoInvalidoException.atencionDeOtroPaciente(idAtencion));
    }

    @Transactional(readOnly = true)
    public List<DocumentoClinicoResumen> listar(Long idPaciente) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        return documentos.findByHistoriaClinicaIdOrderByCreatedAtDescIdDesc(historia.getId()).stream()
                .map(mapper::aResumen)
                .toList();
    }

    /**
     * Abre el contenido de un documento para descargarlo. El flujo lo cierra
     * quien lo escribe en la respuesta.
     */
    @Transactional(readOnly = true)
    public ContenidoDocumento descargar(Long idPaciente, Long idDocumento) {
        DocumentoClinico documento = buscarObligatorio(idPaciente, idDocumento);
        return new ContenidoDocumento(
                almacenamiento.leer(documento.getReferenciaAlmacenamiento()),
                documento.getNombreArchivo(),
                documento.getTipoContenido(),
                documento.getTamanoBytes());
    }

    /**
     * Elimina un documento subido por error, dejando constancia en el registro
     * de auditoria (RF-22, ADR-027).
     *
     * <p>Se borra primero la fila y despues el archivo: si el archivo fallara,
     * la transaccion ya habria confirmado y quedaria un huerfano en disco, que
     * es preferible a una fila sin contenido. El registro de auditoria se
     * escribe en la misma transaccion, de modo que no quede constancia de un
     * borrado que no llego a confirmarse.
     *
     * <p>Una receta no se elimina (RB-33, ADR-101): ADR-081 queda desactivado
     * para esa categoria. Si hay que corregirla, se emite otra.
     */
    @Transactional
    public void eliminar(Long idPaciente, Long idDocumento) {
        DocumentoClinico documento = buscarObligatorio(idPaciente, idDocumento);
        if (documento.getTipo() == TipoDocumentoClinico.RECETA) {
            throw new DocumentoNoEliminableException(idDocumento);
        }
        String referencia = documento.getReferenciaAlmacenamiento();

        documentos.delete(documento);
        auditoria.registrar(
                ACCION_ELIMINAR,
                RECURSO,
                idDocumento,
                "Documento \"" + documento.getNombreArchivo() + "\" ("
                        + documento.getTipo() + ") de la historia clínica del paciente "
                        + idPaciente + ".");
        almacenamiento.eliminar(referencia);
    }

    private DocumentoClinico buscarObligatorio(Long idPaciente, Long idDocumento) {
        HistoriaClinica historia = historias.obtenerDe(idPaciente);
        return documentos.findByIdAndHistoriaClinicaId(idDocumento, historia.getId())
                .orElseThrow(() -> new DocumentoClinicoNoEncontradoException(idDocumento));
    }

    /** Devuelve el tipo de contenido ya normalizado, o falla si no es admisible. */
    private static String exigirArchivoAdmisible(ArchivoSubido archivo) {
        if (archivo.tamanoBytes() <= 0) {
            throw DocumentoClinicoInvalidoException.porArchivoVacio();
        }
        if (!RestriccionesDocumentoClinico.tamanoAdmitido(archivo.tamanoBytes())) {
            throw DocumentoClinicoInvalidoException.porTamano();
        }
        if (!RestriccionesDocumentoClinico.formatoAdmitido(archivo.tipoContenido())) {
            throw DocumentoClinicoInvalidoException.porFormato(archivo.tipoContenido());
        }
        return RestriccionesDocumentoClinico.normalizar(archivo.tipoContenido());
    }
}
