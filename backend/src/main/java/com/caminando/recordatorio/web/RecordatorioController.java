package com.caminando.recordatorio.web;

import com.caminando.recordatorio.service.ServicioRecordatorios;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de recordatorios del paciente (reunion del 2026-10-08, ADR-125). Los ve
 * quien ve cobranza; los crean y marcan hechos Recepcion y la administracion.
 */
@RestController
public class RecordatorioController {

    private final ServicioRecordatorios recordatorios;

    public RecordatorioController(ServicioRecordatorios recordatorios) {
        this.recordatorios = recordatorios;
    }

    @GetMapping("/api/pacientes/{idPaciente}/recordatorios")
    @PreAuthorize(Permisos.RECEPCION_CAJA_O_ADMINISTRADOR)
    public List<RecordatorioDetalle> delPaciente(@PathVariable Long idPaciente) {
        return recordatorios.delPaciente(idPaciente);
    }

    @PostMapping("/api/pacientes/{idPaciente}/recordatorios")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public ResponseEntity<RecordatorioDetalle> crear(
            @PathVariable Long idPaciente, @Valid @RequestBody SolicitudCrearRecordatorio solicitud) {
        RecordatorioDetalle creado = recordatorios.crear(idPaciente, solicitud);
        return ResponseEntity.created(URI.create("/api/recordatorios/" + creado.id())).body(creado);
    }

    @PutMapping("/api/recordatorios/{id}/hecho")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public RecordatorioDetalle marcarHecho(@PathVariable Long id) {
        return recordatorios.marcarHecho(id);
    }
}
