package com.caminando.cita.service;

import com.caminando.cita.repository.CitaRepository;
import com.caminando.cita.web.AvisoCuota;
import com.caminando.cita.web.AvisoPaciente;
import com.caminando.cita.web.AvisoRecordatorio;
import com.caminando.cita.web.AvisosDelDia;
import com.caminando.cita.web.TipoAviso;
import com.caminando.documento.repository.DocumentoClinicoRepository;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.inventario.web.AvisoStock;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.mapper.PacienteMapper;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.AlcancePacientes;
import com.caminando.parametro.service.ServicioParametros;
import com.caminando.paquete.service.ServicioPaquetes;
import com.caminando.recordatorio.service.ServicioRecordatorios;
import com.caminando.security.ContextoSeguridad;
import com.caminando.security.RolSistema;
import com.caminando.security.UsuarioAutenticado;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Avisos de la Agenda sobre los pacientes con cita hoy en la sede (RB-13):
 * inasistencias recurrentes y ausencia de documentos en la historia clinica.
 *
 * <p>El umbral de inasistencias (cuantas en cuantos meses) lo fija el
 * Administrador en la pantalla de Parametros (ADR-112) y lo lee {@code
 * ServicioParametros}; la historia clinica aplica la misma regla desde el
 * mismo sitio, de modo que la Agenda y la ficha nunca discrepan.
 */
@Service
public class ServicioAvisos {

    private final CitaRepository citas;
    private final DocumentoClinicoRepository documentos;
    private final PacienteRepository pacientes;
    private final PacienteMapper pacienteMapper;
    private final ContextoSeguridad contexto;
    private final AlcancePacientes alcance;
    private final ServicioInventario inventario;
    private final ServicioParametros parametros;
    private final ServicioPaquetes paquetes;
    private final ServicioRecordatorios recordatorios;

    public ServicioAvisos(
            CitaRepository citas,
            DocumentoClinicoRepository documentos,
            PacienteRepository pacientes,
            PacienteMapper pacienteMapper,
            ContextoSeguridad contexto,
            AlcancePacientes alcance,
            ServicioInventario inventario,
            ServicioParametros parametros,
            ServicioPaquetes paquetes,
            ServicioRecordatorios recordatorios) {
        this.citas = citas;
        this.documentos = documentos;
        this.pacientes = pacientes;
        this.pacienteMapper = pacienteMapper;
        this.contexto = contexto;
        this.alcance = alcance;
        this.inventario = inventario;
        this.parametros = parametros;
        this.paquetes = paquetes;
        this.recordatorios = recordatorios;
    }

    /**
     * Avisos de pacientes (RB-13) y de stock bajo minimo (RB-30, Fase 2) de la
     * sede. El stock solo lo recibe la administracion (y el Jefe de area de la
 * sede, ADR-123): el inventario es suyo
     * (reunion con el cliente del 2026-09-04) y Recepcion no debe verlo ni
     * aqui.
     */
    @Transactional(readOnly = true)
    public AvisosDelDia avisosDelDia(Long idSede, Instant desde, Instant hasta) {
        contexto.exigirAccesoASede(idSede);
        List<AvisoStock> stockBajoMinimo = contexto.exigirUsuarioActual().esAdministracion()
                ? inventario.bajoMinimo(idSede)
                : List.of();

        int umbralInasistencias = parametros.umbralInasistencias();
        int mesesInasistencias = parametros.mesesInasistencias();
        int diasAvisoCuota = parametros.diasAvisoCuota();
        // Cobranza (ADR-125): no es del Especialista, que no ve pagos (ADR-091).
        boolean veCobranza = veCobranza(contexto.exigirUsuarioActual());
        List<AvisoCuota> cuotas = veCobranza ? avisosDeCuotas(idSede) : List.of();
        List<AvisoRecordatorio> notas = veCobranza ? avisosDeRecordatorios(idSede) : List.of();

        List<Long> idsPacientes = citas.idsPacientesConCitaEnSede(idSede, desde, hasta);
        if (idsPacientes.isEmpty()) {
            return new AvisosDelDia(
                    List.of(), umbralInasistencias, mesesInasistencias, stockBajoMinimo, cuotas, notas, diasAvisoCuota);
        }

        Map<Long, Long> inasistenciasPorPaciente = citas
                .contarInasistenciasDesde(idsPacientes, parametros.desdeInasistenciasRecientes())
                .stream()
                .collect(Collectors.toMap(
                        CitaRepository.ConteoPorPaciente::getIdPaciente, CitaRepository.ConteoPorPaciente::getTotal));
        Map<Long, Long> documentosPorPaciente = documentos.contarPorPacientes(idsPacientes).stream()
                .collect(Collectors.toMap(
                        DocumentoClinicoRepository.ConteoPorPaciente::getIdPaciente,
                        DocumentoClinicoRepository.ConteoPorPaciente::getTotal));
        // Solo pacientes que quien consulta ve (ADR-127): el resto no genera aviso.
        Map<Long, Paciente> pacientePorId = pacientes.findAllById(idsPacientes).stream()
                .filter(alcance::puedeVer)
                .collect(Collectors.toMap(Paciente::getId, Function.identity()));

        List<AvisoPaciente> avisos = new ArrayList<>();
        for (Long idPaciente : idsPacientes) {
            long inasistencias = inasistenciasPorPaciente.getOrDefault(idPaciente, 0L);
            if (inasistencias >= umbralInasistencias) {
                avisoDe(pacientePorId, idPaciente, TipoAviso.INASISTENCIAS_RECURRENTES, (int) inasistencias)
                        .ifPresent(avisos::add);
            }
        }
        for (Long idPaciente : idsPacientes) {
            long totalDocumentos = documentosPorPaciente.getOrDefault(idPaciente, 0L);
            if (totalDocumentos == 0) {
                avisoDe(pacientePorId, idPaciente, TipoAviso.SIN_DOCUMENTOS, null).ifPresent(avisos::add);
            }
        }
        // La marca de problematico (reunion del 2026-09-04) la ven todos los
        // roles; el motivo viaja en el resumen del paciente.
        for (Long idPaciente : idsPacientes) {
            Paciente paciente = pacientePorId.get(idPaciente);
            if (paciente != null && paciente.isProblematico()) {
                avisos.add(new AvisoPaciente(pacienteMapper.aResumen(paciente), TipoAviso.PROBLEMATICO, null));
            }
        }
        return new AvisosDelDia(
                avisos, umbralInasistencias, mesesInasistencias, stockBajoMinimo, cuotas, notas, diasAvisoCuota);
    }

    private static boolean veCobranza(UsuarioAutenticado usuario) {
        return usuario.roles().stream().anyMatch(rol -> ROLES_DE_COBRANZA.contains(rol));
    }

    private static final Set<String> ROLES_DE_COBRANZA = Set.of(
            RolSistema.RECEPCION.nombre(),
            RolSistema.CAJA.nombre(),
            RolSistema.ADMINISTRADOR.nombre(),
            RolSistema.JEFE_AREA.nombre());

    /** Cuotas vencidas o por vencer de los paquetes vendidos en la sede (ADR-125). */
    private List<AvisoCuota> avisosDeCuotas(Long idSede) {
        LocalDate hoy = paquetes.hoy();
        LocalDate avisoHasta = hoy.plusDays(parametros.diasAvisoCuota());
        return paquetes.cuotasParaAvisar(idSede).stream()
                .map(cuota -> new AvisoCuota(
                        pacienteMapper.aResumen(cuota.getPaquete().getPaciente()),
                        cuota.getPaquete().getId(),
                        cuota.getPaquete().getNombre(),
                        cuota.getNumero(),
                        cuota.getPaquete().getCuotas().size(),
                        cuota.getImporte(),
                        cuota.getVenceEl(),
                        ServicioPaquetes.estadoDe(cuota, hoy, avisoHasta)))
                .toList();
    }

    /** Recordatorios cuya fecha ya llego, sin hacer, de los pacientes de la sede (ADR-125). */
    private List<AvisoRecordatorio> avisosDeRecordatorios(Long idSede) {
        return recordatorios.pendientesDeLaSede(idSede).stream()
                .map(nota -> new AvisoRecordatorio(
                        nota.getId(), pacienteMapper.aResumen(nota.getPaciente()), nota.getFecha(), nota.getTexto()))
                .toList();
    }

    /** El paciente casi siempre esta en el mapa; si no (borrado entre las dos consultas), se omite el aviso. */
    private Optional<AvisoPaciente> avisoDe(Map<Long, Paciente> pacientePorId, Long idPaciente, TipoAviso tipo, Integer cantidad) {
        Paciente paciente = pacientePorId.get(idPaciente);
        return paciente == null
                ? Optional.empty()
                : Optional.of(new AvisoPaciente(pacienteMapper.aResumen(paciente), tipo, cantidad));
    }
}
