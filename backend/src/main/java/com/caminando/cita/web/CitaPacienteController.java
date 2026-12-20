package com.caminando.cita.web;

import com.caminando.cita.service.ServicioCita;
import com.caminando.security.Permisos;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Citas de un paciente, para su ficha (RB-23; CU-06).
 *
 * <p>A diferencia de la agenda (RB-07), esta consulta no se restringe por
 * sede: un paciente puede atenderse en cualquiera, igual que su detalle
 * (ADR-066) y su historia clinica (ADR-077). La consultan los cuatro roles
 * del sistema (RF-21, ADR-117), igual que la ficha del paciente.
 */
@RestController
@RequestMapping(CitaPacienteController.RUTA_BASE)
public class CitaPacienteController {

    public static final String RUTA_BASE = "/api/pacientes/{idPaciente}/citas";

    private final ServicioCita citas;

    public CitaPacienteController(ServicioCita citas) {
        this.citas = citas;
    }

    @GetMapping
    @PreAuthorize(Permisos.CUALQUIER_ROL_DE_ATENCION)
    public PaginaCitas listar(
            @PathVariable Long idPaciente,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return citas.buscarPorPaciente(idPaciente, pagina, tamano);
    }
}
