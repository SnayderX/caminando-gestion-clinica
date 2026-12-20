package com.caminando.recordatorio.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.config.ClinicaProperties;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.paciente.service.PacienteNoEncontradoException;
import com.caminando.recordatorio.domain.RecordatorioPaciente;
import com.caminando.recordatorio.repository.RecordatorioPacienteRepository;
import com.caminando.recordatorio.web.RecordatorioDetalle;
import com.caminando.recordatorio.web.SolicitudCrearRecordatorio;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notas de recordatorio con fecha sobre un paciente (reunion del 2026-10-08,
 * ADR-125). Se crean desde su ficha y, desde su fecha, salen en los Avisos de
 * la Agenda de sus sedes (la de registro y las que tienen alguna cita suya)
 * hasta que alguien las marca hechas. Como la ficha, no se restringen por
 * sede (ADR-066); las reglas por rol viven en el controlador.
 */
@Service
public class ServicioRecordatorios {

    static final String RECURSO = "RECORDATORIO";
    static final String ACCION_CREADO = "RECORDATORIO_CREADO";
    static final String ACCION_HECHO = "RECORDATORIO_HECHO";

    private final RecordatorioPacienteRepository recordatorios;
    private final PacienteRepository pacientes;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final AlcancePacientes alcance;
    private final ServicioAuditoria auditoria;
    private final ClinicaProperties clinica;

    public ServicioRecordatorios(
            RecordatorioPacienteRepository recordatorios,
            PacienteRepository pacientes,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            AlcancePacientes alcance,
            ServicioAuditoria auditoria,
            ClinicaProperties clinica) {
        this.recordatorios = recordatorios;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.alcance = alcance;
        this.auditoria = auditoria;
        this.clinica = clinica;
    }

    @Transactional(readOnly = true)
    public List<RecordatorioDetalle> delPaciente(Long idPaciente) {
        obtenerPaciente(idPaciente);
        return recordatorios.findByPaciente_IdOrderByFechaDescIdDesc(idPaciente).stream()
                .map(RecordatorioDetalle::desde)
                .toList();
    }

    @Transactional
    public RecordatorioDetalle crear(Long idPaciente, SolicitudCrearRecordatorio solicitud) {
        Paciente paciente = obtenerPaciente(idPaciente);
        RecordatorioPaciente recordatorio = recordatorios.save(new RecordatorioPaciente(
                paciente,
                solicitud.fecha(),
                solicitud.texto(),
                usuarios.getReferenceById(contexto.exigirUsuarioActual().id()),
                Instant.now()));
        auditoria.registrar(
                ACCION_CREADO, RECURSO, recordatorio.getId(),
                "Recordatorio del " + solicitud.fecha() + " para el paciente " + idPaciente + ".");
        return RecordatorioDetalle.desde(recordatorio);
    }

    @Transactional
    public RecordatorioDetalle marcarHecho(Long id) {
        RecordatorioPaciente recordatorio = recordatorios.findById(id)
                .filter(encontrado -> alcance.puedeVer(encontrado.getPaciente()))
                .orElseThrow(() -> new RecordatorioNoEncontradoException(id));
        if (recordatorio.estaHecho()) {
            throw new RecordatorioYaHechoException(id);
        }
        recordatorio.marcarHecho(usuarios.getReferenceById(contexto.exigirUsuarioActual().id()), Instant.now());
        auditoria.registrar(
                ACCION_HECHO, RECURSO, id,
                "Recordatorio del " + recordatorio.getFecha() + " del paciente "
                        + recordatorio.getPaciente().getId() + " marcado hecho.");
        return RecordatorioDetalle.desde(recordatorio);
    }

    /** Recordatorios sin hacer cuya fecha ya llego, de los pacientes de la sede (Avisos). */
    @Transactional(readOnly = true)
    public List<RecordatorioPaciente> pendientesDeLaSede(Long idSede) {
        return recordatorios.pendientesDeLaSede(idSede, LocalDate.now(clinica.zona()));
    }

    /** Un paciente de un grupo que el usuario no ve no existe para el (ADR-127). */
    private Paciente obtenerPaciente(Long idPaciente) {
        return alcance.exigirVisible(
                pacientes.findById(idPaciente).orElseThrow(() -> new PacienteNoEncontradoException(idPaciente)));
    }
}
