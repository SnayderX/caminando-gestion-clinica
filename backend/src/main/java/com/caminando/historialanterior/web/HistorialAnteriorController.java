package com.caminando.historialanterior.web;

import com.caminando.historialanterior.service.ServicioHistorialAnterior;
import com.caminando.security.Permisos;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Historial del sistema anterior de un paciente (ADR-129), solo lectura. La
 * puerta es la de la historia clinica: Especialista, Recepcion y
 * Administracion; Caja no entra (RF-21, ADR-117).
 */
@RestController
@RequestMapping(HistorialAnteriorController.RUTA_BASE)
@PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
public class HistorialAnteriorController {

    public static final String RUTA_BASE = "/api/pacientes/{idPaciente}/historial-anterior";

    private final ServicioHistorialAnterior historial;

    public HistorialAnteriorController(ServicioHistorialAnterior historial) {
        this.historial = historial;
    }

    @GetMapping
    public List<VisitaAnteriorResumen> listar(@PathVariable Long idPaciente) {
        return historial.delPaciente(idPaciente);
    }
}
