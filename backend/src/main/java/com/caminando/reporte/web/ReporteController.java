package com.caminando.reporte.web;

import com.caminando.common.exportacion.ArchivoExportado;
import com.caminando.reporte.service.ServicioReportes;
import com.caminando.security.Permisos;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de Reportes (RF-19, RF-20; decisiones del equipo del 2026-09-13, puntos
 * 11 y 12; ADR-116): Ingresos, Atenciones, Citas, Ventas y Biomecanica, cada
 * uno en pantalla, en CSV y en PDF con membrete. Los ve Caja y
 * Administracion; Recepcion no. El alcance por sede lo valida el servicio.
 */
@RestController
@RequestMapping(ReporteController.RUTA_BASE)
public class ReporteController {

    public static final String RUTA_BASE = "/api/reportes";

    private final ServicioReportes servicio;

    public ReporteController(ServicioReportes servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/{nombre}")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ReporteDetalle consultar(
            @PathVariable String nombre,
            @RequestParam(required = false) Long idSede,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idEspecialista) {
        return servicio.generar(nombre, idSede, desde, hasta, idEspecialista);
    }

    @GetMapping("/{nombre}/csv")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ResponseEntity<byte[]> csv(
            @PathVariable String nombre,
            @RequestParam(required = false) Long idSede,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idEspecialista) {
        return descarga(servicio.csv(nombre, idSede, desde, hasta, idEspecialista));
    }

    @GetMapping("/{nombre}/pdf")
    @PreAuthorize(Permisos.CAJA_O_ADMINISTRADOR)
    public ResponseEntity<byte[]> pdf(
            @PathVariable String nombre,
            @RequestParam(required = false) Long idSede,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idEspecialista) {
        return descarga(servicio.pdf(nombre, idSede, desde, hasta, idEspecialista));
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
