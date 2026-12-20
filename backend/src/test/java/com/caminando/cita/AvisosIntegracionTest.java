package com.caminando.cita;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.documento.domain.DocumentoClinico;
import com.caminando.documento.domain.TipoDocumentoClinico;
import com.caminando.documento.repository.DocumentoClinicoRepository;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.historiaclinica.repository.HistoriaClinicaRepository;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Avisos de la Agenda sobre los pacientes con cita hoy en la sede (RB-13):
 * inasistencias recurrentes y ausencia de documentos en la historia clinica.
 * El umbral es el sembrado por V25 (3 en 6 meses); cambiarlo se prueba en
 * {@code ParametroIntegracionTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class AvisosIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION_AMERICA = "recepcion.avisos.america";
    private static final String RECEPCION_KIDS = "recepcion.avisos.kids";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private EspecialistaRepository especialistas;

    @Autowired
    private PacienteRepository pacientes;

    @Autowired
    private CitaRepository citas;

    @Autowired
    private HistoriaClinicaRepository historias;

    @Autowired
    private DocumentoClinicoRepository documentos;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idEspecialista;
    private Sede america;
    private Especialista especialista;

    @BeforeEach
    void prepararDatos() {
        america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        idAmerica = america.getId();
        Sede kids = sedes.findByCodigo("KI").orElseThrow(
                () -> new IllegalStateException("Falta la sede KI sembrada por V3."));

        Usuario recepcionAmerica = new Usuario(RECEPCION_AMERICA, passwordEncoder.encode(CONTRASENA), true);
        recepcionAmerica.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcionAmerica.getSedes().add(america);
        usuarios.save(recepcionAmerica);

        Usuario recepcionKids = new Usuario(RECEPCION_KIDS, passwordEncoder.encode(CONTRASENA), true);
        recepcionKids.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcionKids.getSedes().add(kids);
        usuarios.save(recepcionKids);

        Usuario cuentaEspecialista = new Usuario("especialista.avisos", passwordEncoder.encode(CONTRASENA), true);
        cuentaEspecialista.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaEspecialista);
        especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialistas.save(especialista);
        idEspecialista = especialista.getId();
    }

    @Test
    void sinPacientesConCitaHoyNoHayAvisos() throws Exception {
        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(0))
                .andExpect(jsonPath("$.umbralInasistencias").value(3))
                .andExpect(jsonPath("$.mesesInasistencias").value(6));
    }

    @Test
    void avisaInasistenciasRecurrentesAlLlegarAlUmbral() throws Exception {
        // Con documento, para aislar el aviso de inasistencias del de "sin documentos".
        Paciente paciente = crearPacienteConDocumento("AM-900001");
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(10, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(20, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now());

        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(1))
                .andExpect(jsonPath("$.avisos[0].paciente.id").value(paciente.getId()))
                .andExpect(jsonPath("$.avisos[0].tipo").value("INASISTENCIAS_RECURRENTES"))
                .andExpect(jsonPath("$.avisos[0].cantidad").value(3));
    }

    @Test
    void avisaDelPacienteProblematicoConSuMotivo() throws Exception {
        // Con documento, para que el unico aviso sea la marca (reunion del 2026-09-04).
        Paciente paciente = crearPacienteConDocumento("AM-900009");
        paciente.marcarProblematico(true, "Faltó tres veces sin avisar");
        pacientes.save(paciente);
        crearCitaEn(paciente, EstadoCita.PENDIENTE, Instant.now());

        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(1))
                .andExpect(jsonPath("$.avisos[0].tipo").value("PROBLEMATICO"))
                .andExpect(jsonPath("$.avisos[0].paciente.problematico").value(true))
                .andExpect(jsonPath("$.avisos[0].paciente.motivoProblematico").value("Faltó tres veces sin avisar"));
    }

    @Test
    void noAvisaPorDebajoDelUmbral() throws Exception {
        Paciente paciente = crearPacienteConDocumento("AM-900002");
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(10, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now());

        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(0));
    }

    @Test
    void avisaSinDocumentosEnLaHistoriaClinica() throws Exception {
        Paciente paciente = crearPaciente("AM-900003");
        crearCitaEn(paciente, EstadoCita.PENDIENTE, Instant.now());

        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(1))
                .andExpect(jsonPath("$.avisos[0].tipo").value("SIN_DOCUMENTOS"))
                .andExpect(jsonPath("$.avisos[0].cantidad").doesNotExist());
    }

    @Test
    void noAvisaSiYaTieneAlgunDocumento() throws Exception {
        Paciente paciente = crearPaciente("AM-900004");
        crearCitaEn(paciente, EstadoCita.PENDIENTE, Instant.now());
        HistoriaClinica historia = historias.save(new HistoriaClinica(paciente));
        documentos.save(new DocumentoClinico(
                historia, TipoDocumentoClinico.EXAMEN, "examen.pdf", "application/pdf", 1024, "ref-1"));

        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(0));
    }

    @Test
    void noAvisaDeUnPacienteSinCitaHoy() throws Exception {
        Paciente paciente = crearPaciente("AM-900005");
        // Tres inasistencias, pero ninguna hoy: no debe avisar.
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(40, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(50, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(60, ChronoUnit.DAYS));

        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(0));
    }

    @Test
    void unaRecepcionDeOtraSedeNoPuedeVerLosAvisos() throws Exception {
        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", inicioDeHoy())
                        .param("hasta", finDeHoy())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_KIDS)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    private Paciente crearPaciente(String codigo) {
        return pacientes.save(new Paciente(codigo, america));
    }

    /** Con un documento en su historia, para que no dispare el aviso de "sin documentos" de paso. */
    private Paciente crearPacienteConDocumento(String codigo) {
        Paciente paciente = crearPaciente(codigo);
        HistoriaClinica historia = historias.save(new HistoriaClinica(paciente));
        documentos.save(new DocumentoClinico(
                historia, TipoDocumentoClinico.EXAMEN, "examen.pdf", "application/pdf", 1024, "ref-" + codigo));
        return paciente;
    }

    private void crearCitaEn(Paciente paciente, EstadoCita estado, Instant fechaHoraInicio) {
        citas.save(new Cita(america, especialista, paciente, fechaHoraInicio, 30, estado, null));
    }

    private static String inicioDeHoy() {
        return Instant.now().minus(1, ChronoUnit.DAYS).toString();
    }

    private static String finDeHoy() {
        return Instant.now().plus(1, ChronoUnit.DAYS).toString();
    }

    private String autorizacion(String identificador) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificadorAcceso\": \"" + identificador
                                + "\", \"contrasena\": \"" + CONTRASENA + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return "Bearer " + cuerpo.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
    }
}
