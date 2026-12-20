package com.caminando.historialanterior.service;

import com.caminando.historialanterior.repository.VisitaAnteriorRepository;
import com.caminando.historialanterior.web.VisitaAnteriorResumen;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.paciente.service.PacienteNoEncontradoException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta del historial del sistema anterior de un paciente (ADR-129). Pasa
 * por la misma puerta que su ficha: un paciente de otro grupo de sedes no
 * existe para quien consulta (ADR-127).
 */
@Service
public class ServicioHistorialAnterior {

    private final VisitaAnteriorRepository visitas;
    private final PacienteRepository pacientes;
    private final AlcancePacientes alcance;

    public ServicioHistorialAnterior(
            VisitaAnteriorRepository visitas, PacienteRepository pacientes, AlcancePacientes alcance) {
        this.visitas = visitas;
        this.pacientes = pacientes;
        this.alcance = alcance;
    }

    @Transactional(readOnly = true)
    public List<VisitaAnteriorResumen> delPaciente(Long idPaciente) {
        alcance.exigirVisible(
                pacientes.findById(idPaciente).orElseThrow(() -> new PacienteNoEncontradoException(idPaciente)));
        return visitas.delPaciente(idPaciente).stream().map(VisitaAnteriorResumen::desde).toList();
    }
}
