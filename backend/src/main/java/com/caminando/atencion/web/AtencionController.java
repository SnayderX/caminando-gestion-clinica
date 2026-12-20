package com.caminando.atencion.web;

import com.caminando.atencion.service.ServicioAtencion;
import com.caminando.cita.web.CitaDetalle;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de la atencion de una cita (RF-10; CU-10).
 *
 * <p>Cuelga de la cita porque la relacion es 1:1 (ADR-037), igual que la
 * historia clinica cuelga del paciente. La realiza el Especialista, pero
 * registrarla en el sistema tambien lo puede hacer Recepcion o Administracion
 * (nota de dominio "Actores"): el especialista no siempre esta usando la
 * aplicacion, y la cita no puede quedar Pendiente para siempre por eso. Queda
 * quien la registro (RF-22), distinto del especialista que figura en la cita.
 * Corregirla admite los mismos roles en la puerta, pero el servicio solo
 * deja pasar al especialista de la cita y a quien la registro (RB-32).
 * Consultarla admite los mismos tres roles; Caja no entra (RF-21, ADR-117).
 */
@RestController
@RequestMapping(AtencionController.RUTA_BASE)
public class AtencionController {

    public static final String RUTA_BASE = "/api/citas/{idCita}/atencion";

    private final ServicioAtencion atenciones;

    public AtencionController(ServicioAtencion atenciones) {
        this.atenciones = atenciones;
    }

    @PostMapping
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public AtencionDetalle registrar(
            @PathVariable Long idCita, @Valid @RequestBody(required = false) SolicitudRegistrarAtencion solicitud) {
        return atenciones.registrar(
                idCita, solicitud == null ? SolicitudRegistrarAtencion.soloObservacion(null) : solicitud);
    }

    @PutMapping
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public AtencionDetalle editar(
            @PathVariable Long idCita, @Valid @RequestBody SolicitudRegistrarAtencion solicitud) {
        return atenciones.editar(idCita, solicitud);
    }

    @GetMapping
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public AtencionDetalle consultar(@PathVariable Long idCita) {
        return atenciones.consultarPorCita(idCita);
    }

    /**
     * Corrige quien atendio la cita (2026-12-16): Recepcion y Administracion,
     * no el Especialista ni Caja.
     */
    @PutMapping("/especialista")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle corregirEspecialista(
            @PathVariable Long idCita, @Valid @RequestBody SolicitudCorregirEspecialista solicitud) {
        return atenciones.corregirEspecialista(idCita, solicitud);
    }

    /** Que procedimientos ofrecer primero en el formulario de la atencion. */
    @GetMapping("/procedimientos-sugeridos")
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public ProcedimientosSugeridos procedimientosSugeridos(@PathVariable Long idCita) {
        return atenciones.sugeridosParaCita(idCita);
    }
}
