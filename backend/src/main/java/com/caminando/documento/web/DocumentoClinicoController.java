package com.caminando.documento.web;

import com.caminando.documento.domain.TipoDocumentoClinico;
import com.caminando.documento.service.ServicioDocumentoClinico;
import com.caminando.security.Permisos;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * API de documentos clinicos (RF-14, RF-15; CU-13).
 *
 * <p>Cuelga de la historia clinica porque es a ella a la que se asocian los
 * documentos (RB-19). Como en la historia clinica, la puerta es Especialista,
 * Recepcion y Administracion; Caja no entra (RF-21, ADR-117).
 */
@RestController
@RequestMapping(DocumentoClinicoController.RUTA_BASE)
@PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
public class DocumentoClinicoController {

    public static final String RUTA_BASE = "/api/pacientes/{idPaciente}/historia-clinica/documentos";

    private final ServicioDocumentoClinico documentos;

    public DocumentoClinicoController(ServicioDocumentoClinico documentos) {
        this.documentos = documentos;
    }

    /** Subida de un documento. El tipo es la categoria clinica (ADR-034). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentoClinicoResumen> subir(
            @PathVariable Long idPaciente,
            @RequestParam TipoDocumentoClinico tipo,
            @RequestParam MultipartFile archivo,
            @RequestParam(required = false) Long idAtencion) {
        DocumentoClinicoResumen creado = documentos.subir(idPaciente, tipo, archivoSubido(archivo), idAtencion);
        URI ubicacion = URI.create(
                "/api/pacientes/" + idPaciente + "/historia-clinica/documentos/" + creado.id());
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @GetMapping
    public List<DocumentoClinicoResumen> listar(@PathVariable Long idPaciente) {
        return documentos.listar(idPaciente);
    }

    /**
     * Descarga del contenido. Se devuelve como adjunto y con el tipo de
     * contenido almacenado, que ya paso el filtro de formatos admitidos.
     */
    @GetMapping("/{idDocumento}/contenido")
    public ResponseEntity<InputStreamResource> descargar(
            @PathVariable Long idPaciente, @PathVariable Long idDocumento) {
        ContenidoDocumento contenido = documentos.descargar(idPaciente, idDocumento);
        ContentDisposition disposicion = ContentDisposition.attachment()
                .filename(contenido.nombreArchivo(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .contentType(MediaType.parseMediaType(contenido.tipoContenido()))
                .contentLength(contenido.tamanoBytes())
                .body(new InputStreamResource(contenido.contenido()));
    }

    /** Eliminacion de un documento subido por error. Queda auditada (RF-22). */
    @DeleteMapping("/{idDocumento}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Long idPaciente, @PathVariable Long idDocumento) {
        documentos.eliminar(idPaciente, idDocumento);
        return ResponseEntity.noContent().build();
    }

    /**
     * Traduce el archivo multipart al objeto que entiende el servicio.
     *
     * <p>Del nombre solo se conserva el del archivo: algunos navegadores envian
     * la ruta completa y esa ruta no debe llegar ni a la base ni al disco.
     */
    private static ArchivoSubido archivoSubido(MultipartFile archivo) {
        try {
            return new ArchivoSubido(
                    nombreLimpio(archivo.getOriginalFilename()),
                    archivo.getContentType(),
                    archivo.getSize(),
                    archivo.getInputStream());
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el archivo subido.", e);
        }
    }

    private static String nombreLimpio(String nombreOriginal) {
        String limpio = StringUtils.getFilename(StringUtils.cleanPath(
                nombreOriginal == null ? "" : nombreOriginal));
        return limpio == null || limpio.isBlank() ? "documento" : limpio;
    }
}
