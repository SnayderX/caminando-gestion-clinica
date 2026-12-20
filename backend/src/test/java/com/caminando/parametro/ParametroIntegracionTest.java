package com.caminando.parametro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoria;
import com.caminando.audit.RegistroAuditoriaRepository;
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
import java.util.List;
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
 * Parametros del sistema de extremo a extremo (RF-13, ADR-112): lectura con
 * los valores sembrados por V25, actualizacion por el Administrador con
 * auditoria, alcance por rol, validacion del rango y, sobre todo, que el
 * aviso de inasistencias de la Agenda cambia cuando cambia el umbral.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class ParametroIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.parametros";
    private static final String RECEPCION = "recepcion.parametros";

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
    private RegistroAuditoriaRepository registros;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Sede america;
    private Especialista especialista;

    @BeforeEach
    void prepararDatos() {
        america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.setNombres("Ana");
        administrador.setApellidos("Admin");
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario cuentaEspecialista = new Usuario("especialista.parametros", passwordEncoder.encode(CONTRASENA), true);
        cuentaEspecialista.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaEspecialista);
        especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialistas.save(especialista);
    }

    // --- Lectura ---

    @Test
    void elAdministradorLeeLosValoresSembradosSinQuienLosCambio() throws Exception {
        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbralInasistencias").value(3))
                .andExpect(jsonPath("$.mesesInasistencias").value(6))
                .andExpect(jsonPath("$.actualizadoPor").doesNotExist())
                .andExpect(jsonPath("$.actualizadoEn").doesNotExist());
    }

    @Test
    void recepcionNoLeeNiCambiaLosParametros() throws Exception {
        String autorizacion = autorizacion(RECEPCION);

        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(2, 3)))
                .andExpect(status().isForbidden());
    }

    // --- Actualizacion ---

    @Test
    void elAdministradorCambiaElUmbralYQuedaQuienYCuandoConAuditoria() throws Exception {
        String autorizacion = autorizacion(ADMINISTRADOR);

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(2, 12)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbralInasistencias").value(2))
                .andExpect(jsonPath("$.mesesInasistencias").value(12))
                .andExpect(jsonPath("$.actualizadoPor").value("Ana Admin"))
                .andExpect(jsonPath("$.actualizadoEn").isNotEmpty());

        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbralInasistencias").value(2))
                .andExpect(jsonPath("$.mesesInasistencias").value(12));

        List<RegistroAuditoria> auditados = registros.findAll().stream()
                .filter(registro -> "PARAMETROS_ACTUALIZADOS".equals(registro.getAccion()))
                .toList();
        assertThat(auditados).hasSize(1);
        assertThat(auditados.get(0).getTipoRecurso()).isEqualTo("PARAMETRO");
        assertThat(auditados.get(0).getIdentificadorAcceso()).isEqualTo(ADMINISTRADOR);
        assertThat(auditados.get(0).getDetalle())
                .contains("antes 3 inasistencias en 6 meses")
                .contains("ahora 2 inasistencias en 12 meses");
    }

    @Test
    void losDiasDeAvisoDeUnaCuotaArrancanEnTresYSeCambianConLoDemas() throws Exception {
        String autorizacion = autorizacion(ADMINISTRADOR);
        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(jsonPath("$.diasAvisoCuota").value(3));

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(3, 6, 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasAvisoCuota").value(7));

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(3, 6, 61)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("parametro_invalido"));
    }

    @Test
    void rechazaValoresFueraDeRangoSinCambiarNada() throws Exception {
        String autorizacion = autorizacion(ADMINISTRADOR);

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(0, 6)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("parametro_invalido"));

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(3, 61)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("parametro_invalido"));

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"umbralInasistencias\": 3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));

        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbralInasistencias").value(3))
                .andExpect(jsonPath("$.mesesInasistencias").value(6));
    }

    // --- Efecto sobre los avisos (RB-13) ---

    @Test
    void bajarElUmbralHaceQueElAvisoDeInasistenciasAparezca() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        // Con documento, para aislar el aviso de inasistencias del de "sin documentos".
        Paciente paciente = crearPacienteConDocumento("AM-910001");
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(10, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now());

        // Con 3 en 6 meses, dos inasistencias no avisan.
        mockMvc.perform(avisosDelDia().header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(0))
                .andExpect(jsonPath("$.umbralInasistencias").value(3));

        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(2, 6)))
                .andExpect(status().isOk());

        // Con 2 en 6 meses, las mismas dos inasistencias si avisan, y el aviso dice el umbral nuevo.
        mockMvc.perform(avisosDelDia().header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(1))
                .andExpect(jsonPath("$.avisos[0].tipo").value("INASISTENCIAS_RECURRENTES"))
                .andExpect(jsonPath("$.avisos[0].paciente.id").value(paciente.getId()))
                .andExpect(jsonPath("$.umbralInasistencias").value(2));

        // La ficha del paciente aplica la misma regla desde el mismo sitio.
        mockMvc.perform(get("/api/pacientes/" + paciente.getId() + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbralInasistencias").value(2))
                .andExpect(jsonPath("$.inasistenciasRecientes").value(2))
                .andExpect(jsonPath("$.inasistenciasRecurrentes").value(true));
    }

    @Test
    void acortarLaVentanaDejaFueraLasInasistenciasViejas() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        Paciente paciente = crearPacienteConDocumento("AM-910002");
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(100, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now().minus(10, ChronoUnit.DAYS));
        crearCitaEn(paciente, EstadoCita.NO_ASISTIO, Instant.now());

        mockMvc.perform(avisosDelDia().header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(1));

        // Un mes de ventana: la inasistencia de hace 100 dias ya no cuenta y quedan dos, bajo el umbral de 3.
        mockMvc.perform(put("/api/parametros")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(3, 1)))
                .andExpect(status().isOk());

        mockMvc.perform(avisosDelDia().header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(0))
                .andExpect(jsonPath("$.mesesInasistencias").value(1));
    }

    // --- Utilidades ---

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder avisosDelDia() {
        return get("/api/citas/avisos-del-dia")
                .param("idSede", String.valueOf(america.getId()))
                .param("desde", Instant.now().minus(1, ChronoUnit.DAYS).toString())
                .param("hasta", Instant.now().plus(1, ChronoUnit.DAYS).toString());
    }

    private static String cuerpo(int umbral, int meses) {
        return cuerpo(umbral, meses, 3);
    }

    private static String cuerpo(int umbral, int meses, int diasAvisoCuota) {
        return "{\"umbralInasistencias\": " + umbral + ", \"mesesInasistencias\": " + meses
                + ", \"diasAvisoCuota\": " + diasAvisoCuota + "}";
    }

    private Paciente crearPacienteConDocumento(String codigo) {
        Paciente paciente = pacientes.save(new Paciente(codigo, america));
        HistoriaClinica historia = historias.save(new HistoriaClinica(paciente));
        documentos.save(new DocumentoClinico(
                historia, TipoDocumentoClinico.EXAMEN, "examen.pdf", "application/pdf", 1024, "ref-" + codigo));
        return paciente;
    }

    private void crearCitaEn(Paciente paciente, EstadoCita estado, Instant fechaHoraInicio) {
        citas.save(new Cita(america, especialista, paciente, fechaHoraInicio, 30, estado, null));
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
