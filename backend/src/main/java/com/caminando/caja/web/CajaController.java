package com.caminando.caja.web;

import com.caminando.caja.service.ServicioCierreCaja;
import com.caminando.common.exportacion.ArchivoExportado;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de Caja (RF-18; decisiones del equipo del 2026-09-13, punto 14;
 * ADR-115). Consultar la caja de un dia, cerrarla y descargar los cierres es
 * de Caja y Administracion; Recepcion cobra pero no ve la caja. El alcance
 * por sede lo valida el servicio.
 */
@RestController
@RequestMapping(CajaController.RUTA_BASE)
public class CajaController {

    public static final String RUTA_BASE = "/api/caja";

    private final ServicioCierreCaja servicio;

    public CajaController(ServicioCierreCaja servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/resumen")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ResumenCajaDia resumen(
            @RequestParam Long idSede, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return servicio.resumenDelDia(idSede, fecha);
    }

    @PostMapping("/cierres")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ResponseEntity<CierreCajaDetalle> cerrar(@Valid @RequestBody SolicitudCerrarCaja solicitud) {
        CierreCajaDetalle cierre = servicio.cerrar(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/cierres/" + cierre.id())).body(cierre);
    }

    @GetMapping("/cierres")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public List<CierreCajaResumen> listar(
            @RequestParam Long idSede,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.listar(idSede, desde, hasta);
    }

    @GetMapping("/cierres/{id}")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public CierreCajaDetalle consultar(@PathVariable Long id) {
        return servicio.consultar(id);
    }

    @GetMapping("/cierres/{id}/pdf")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return descarga(servicio.pdf(id));
    }

    @GetMapping("/cierres/{id}/csv")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ResponseEntity<byte[]> csv(@PathVariable Long id) {
        return descarga(servicio.csv(id));
    }

    private static ResponseEntity<byte[]> descarga(ArchivoExportado archivo) {
        ContentDisposition disposicion = ContentDisposition.attachment()
                .filename(archivo.nombre(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .contentType(MediaType.parseMediaType(archivo.tipoContenido()))
                .contentLength(archivo.contenido().length)
                .body(archivo.contenido());
    }
}
