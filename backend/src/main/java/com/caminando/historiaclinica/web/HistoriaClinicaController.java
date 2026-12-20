package com.caminando.historiaclinica.web;

import com.caminando.historiaclinica.service.ServicioHistoriaClinica;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de la historia clinica (RF-11, RF-24; CU-18).
 *
 * <p>Cuelga del paciente porque la relacion es 1:1 y la pantalla la abre desde
 * su detalle (ADR-038). Consultarla y actualizar los antecedentes son de
 * Especialista, Recepcion y Administracion; Caja no entra (RF-21, ADR-117),
 * acotando ADR-077. La evaluacion inicial la firma el Especialista, asi que
 * solo el la guarda.
 */
@RestController
@RequestMapping(HistoriaClinicaController.RUTA_BASE)
public class HistoriaClinicaController {

    public static final String RUTA_BASE = "/api/pacientes/{idPaciente}/historia-clinica";

    private final ServicioHistoriaClinica historias;

    public HistoriaClinicaController(ServicioHistoriaClinica historias) {
        this.historias = historias;
    }

    @GetMapping
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public HistoriaClinicaDetalle consultar(@PathVariable Long idPaciente) {
        return historias.consultarPorPaciente(idPaciente);
    }

    @PutMapping("/antecedentes")
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public AntecedentesDetalle actualizarAntecedentes(
            @PathVariable Long idPaciente, @Valid @RequestBody SolicitudActualizarAntecedentes solicitud) {
        return historias.actualizarAntecedentes(idPaciente, solicitud);
    }

    @PutMapping("/evaluacion-podologica")
    @PreAuthorize(Permisos.ESPECIALISTA)
    public EvaluacionPodologicaDetalle guardarEvaluacionPodologica(
            @PathVariable Long idPaciente, @Valid @RequestBody SolicitudGuardarEvaluacionPodologica solicitud) {
        return historias.guardarEvaluacionPodologica(idPaciente, solicitud);
    }
}
