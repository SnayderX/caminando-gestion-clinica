package com.caminando.fisioterapia.web;

import com.caminando.fisioterapia.service.ServicioFisioterapia;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ficha de evaluacion fisioterapeutica inicial (RF-25). Cuelga de la historia
 * clinica como la podologica: se lee dentro de ella y se guarda aqui con un
 * unico {@code PUT} que crea o reemplaza. La puerta por rol es Especialista;
 * que ademas sea de Fisioterapia lo comprueba el servicio.
 */
@RestController
@RequestMapping(EvaluacionFisioterapeuticaController.RUTA_BASE)
public class EvaluacionFisioterapeuticaController {

    public static final String RUTA_BASE = "/api/pacientes/{idPaciente}/historia-clinica/evaluacion-fisioterapeutica";

    private final ServicioFisioterapia fisioterapia;

    public EvaluacionFisioterapeuticaController(ServicioFisioterapia fisioterapia) {
        this.fisioterapia = fisioterapia;
    }

    @PutMapping
    @PreAuthorize(Permisos.ESPECIALISTA)
    public EvaluacionFisioterapeuticaDetalle guardar(
            @PathVariable Long idPaciente, @Valid @RequestBody SolicitudGuardarEvaluacionFisioterapeutica solicitud) {
        return fisioterapia.guardarEvaluacion(idPaciente, solicitud);
    }
}
