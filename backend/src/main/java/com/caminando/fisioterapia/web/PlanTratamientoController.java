package com.caminando.fisioterapia.web;

import com.caminando.fisioterapia.service.ServicioFisioterapia;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Planes de tratamiento de Fisioterapia de un paciente (RF-25, CU-19).
 *
 * <p>Cuelgan del paciente porque viven en su historia y la pantalla los abre
 * desde su ficha. Consultarlos es de Especialista, Recepcion y Administracion
 * como el resto de la historia clinica (RF-21, ADR-117, acotando ADR-077);
 * abrir, corregir y cerrar exigen el rol Especialista en la puerta y, en el
 * servicio, que el perfil sea de Fisioterapia. Las sesiones no tienen
 * operacion propia: se crean al registrar la atencion de la cita
 * ({@code AtencionController}).
 */
@RestController
@RequestMapping(PlanTratamientoController.RUTA_BASE)
public class PlanTratamientoController {

    public static final String RUTA_BASE = "/api/pacientes/{idPaciente}/planes-tratamiento";

    private final ServicioFisioterapia fisioterapia;

    public PlanTratamientoController(ServicioFisioterapia fisioterapia) {
        this.fisioterapia = fisioterapia;
    }

    @GetMapping
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public PlanesTratamientoDetalle consultar(@PathVariable Long idPaciente) {
        return fisioterapia.consultarPlanes(idPaciente);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Permisos.ESPECIALISTA)
    public PlanTratamientoDetalle abrir(
            @PathVariable Long idPaciente, @Valid @RequestBody SolicitudGuardarPlanTratamiento solicitud) {
        return fisioterapia.abrirPlan(idPaciente, solicitud);
    }

    @PutMapping("/{idPlan}")
    @PreAuthorize(Permisos.ESPECIALISTA)
    public PlanTratamientoDetalle editar(
            @PathVariable Long idPaciente,
            @PathVariable Long idPlan,
            @Valid @RequestBody SolicitudGuardarPlanTratamiento solicitud) {
        return fisioterapia.editarPlan(idPaciente, idPlan, solicitud);
    }

    @PutMapping("/{idPlan}/cerrar")
    @PreAuthorize(Permisos.ESPECIALISTA)
    public PlanTratamientoDetalle cerrar(
            @PathVariable Long idPaciente,
            @PathVariable Long idPlan,
            @Valid @RequestBody SolicitudCerrarPlanTratamiento solicitud) {
        return fisioterapia.cerrarPlan(idPaciente, idPlan, solicitud);
    }
}
