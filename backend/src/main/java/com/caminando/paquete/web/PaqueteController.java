package com.caminando.paquete.web;

import com.caminando.paquete.service.ServicioPaquetes;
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
 * API de paquetes en cuotas (reunion del 2026-10-08, ADR-125).
 *
 * <p>El catalogo lo edita el Administrador; lo consultan quienes asignan y el
 * Jefe de area, en solo lectura (ADR-123). Los paquetes del paciente los ve
 * quien ve cobranza; asignar, cobrar, anular el cobro y abandonar son de
 * Recepcion y la administracion, en la sede del paquete (el servicio lo
 * exige).
 */
@RestController
public class PaqueteController {

    public static final String RUTA_CATALOGO = "/api/paquetes";

    private final ServicioPaquetes paquetes;

    public PaqueteController(ServicioPaquetes paquetes) {
        this.paquetes = paquetes;
    }

    @GetMapping(RUTA_CATALOGO)
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public List<PaqueteDetalle> listarCatalogo() {
        return paquetes.listarCatalogo();
    }

    @PostMapping(RUTA_CATALOGO)
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public ResponseEntity<PaqueteDetalle> crear(@Valid @RequestBody SolicitudGuardarPaquete solicitud) {
        PaqueteDetalle creado = paquetes.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_CATALOGO + "/" + creado.id())).body(creado);
    }

    @PutMapping(RUTA_CATALOGO + "/{id}")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public PaqueteDetalle actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudGuardarPaquete solicitud) {
        return paquetes.actualizar(id, solicitud);
    }

    @GetMapping("/api/pacientes/{idPaciente}/paquetes")
    @PreAuthorize(Permisos.RECEPCION_CAJA_O_ADMINISTRADOR)
    public List<PaquetePacienteDetalle> delPaciente(@PathVariable Long idPaciente) {
        return paquetes.delPaciente(idPaciente);
    }

    @PostMapping("/api/pacientes/{idPaciente}/paquetes")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public ResponseEntity<PaquetePacienteDetalle> asignar(
            @PathVariable Long idPaciente, @Valid @RequestBody SolicitudAsignarPaquete solicitud) {
        PaquetePacienteDetalle asignado = paquetes.asignar(idPaciente, solicitud);
        return ResponseEntity.created(URI.create("/api/paquetes-paciente/" + asignado.id())).body(asignado);
    }

    @PutMapping("/api/paquetes-paciente/{id}/abandonar")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public PaquetePacienteDetalle abandonar(@PathVariable Long id, @Valid @RequestBody SolicitudConMotivo solicitud) {
        return paquetes.abandonar(id, solicitud.motivo());
    }

    @PostMapping("/api/paquetes-paciente/{id}/cuotas/{numero}/pago")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public PaquetePacienteDetalle pagarCuota(
            @PathVariable Long id, @PathVariable int numero, @Valid @RequestBody SolicitudPagarCuota solicitud) {
        return paquetes.pagarCuota(id, numero, solicitud);
    }

    @PutMapping("/api/paquetes-paciente/{id}/cuotas/{numero}/pago/anular")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public PaquetePacienteDetalle anularPagoCuota(
            @PathVariable Long id, @PathVariable int numero, @Valid @RequestBody SolicitudConMotivo solicitud) {
        return paquetes.anularPagoCuota(id, numero, solicitud.motivo());
    }
}
