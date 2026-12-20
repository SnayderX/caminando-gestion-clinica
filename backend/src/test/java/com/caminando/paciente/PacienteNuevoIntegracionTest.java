package com.caminando.paciente;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.security.RolSistema;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Paciente nuevo (decision del 2026-12-08): el que nunca tuvo una cita
 * atendida, ni en Caminando ni en el sistema anterior (ADR-129). La ficha y la
 * busqueda lo dicen del paciente; la agenda, de cada cita: es su primera vez si
 * no tenia ninguna atendida antes, asi que la marca no desaparece al atenderla.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class PacienteNuevoIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.america.nuevo";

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    private Long idAmerica;
    private Long idPodologo;
    private String recepcion;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();

        Usuario cuentaRecepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        cuentaRecepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        cuentaRecepcion.getSedes().add(america);
        usuarios.save(cuentaRecepcion);

        Usuario cuenta = new Usuario("podologo.nuevo", passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        idPodologo = especialistas.save(podologo).getId();

        recepcion = autorizacion(RECEPCION);
    }

    @Test
    void sinNingunaAtencionEsNuevoEnLaFichaEnLaBusquedaYEnLaAgenda() throws Exception {
        long idPaciente = crearPaciente("50000001");
        long idCita = crearCita(idPaciente, "2031-05-02T14:00:00Z");

        mockMvc.perform(get("/api/pacientes/" + idPaciente).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nuevo").value(true));
        mockMvc.perform(get("/api/pacientes").param("busqueda", "50000001").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.contenido[0].nuevo").value(true));
        mockMvc.perform(agenda())
                .andExpect(jsonPath("$.contenido[0].id").value(idCita))
                .andExpect(jsonPath("$.contenido[0].pacienteNuevo").value(true));
    }

    @Test
    void alAtenderloDejaDeSerNuevoPeroSuPrimeraCitaConservaLaMarca() throws Exception {
        long idPaciente = crearPaciente("50000002");
        long primera = crearCita(idPaciente, "2031-05-02T14:00:00Z");
        long segunda = crearCita(idPaciente, "2031-05-02T16:00:00Z");
        jdbc.update("update cita set estado = 'ATENDIDO' where id = ?", primera);

        mockMvc.perform(get("/api/pacientes/" + idPaciente).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.nuevo").value(false));
        mockMvc.perform(get("/api/pacientes").param("busqueda", "50000002").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.contenido[0].nuevo").value(false));
        mockMvc.perform(agenda())
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.contenido[?(@.id == " + primera + ")].pacienteNuevo").value(true))
                .andExpect(jsonPath("$.contenido[?(@.id == " + segunda + ")].pacienteNuevo").value(false));
    }

    @Test
    void unaVisitaAtendidaDelSistemaAnteriorLoHaceConocido() throws Exception {
        long idConocido = crearPaciente("50000003");
        visitaAnterior(idConocido, "ATENDIDA", 1);
        long idCita = crearCita(idConocido, "2031-05-02T14:00:00Z");
        // Una inasistencia antigua no cuenta como atencion.
        long idSoloFalto = crearPaciente("50000004");
        visitaAnterior(idSoloFalto, "NO_ASISTIO", 2);

        mockMvc.perform(get("/api/pacientes/" + idConocido).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.nuevo").value(false));
        mockMvc.perform(agenda())
                .andExpect(jsonPath("$.contenido[0].id").value(idCita))
                .andExpect(jsonPath("$.contenido[0].pacienteNuevo").value(false));
        mockMvc.perform(get("/api/pacientes/" + idSoloFalto).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.nuevo").value(true));
    }

    @Test
    void unaCitaDisponibleSinPacienteNoEsDePacienteNuevo() throws Exception {
        crearCita(null, "2031-05-02T14:00:00Z");

        mockMvc.perform(agenda()).andExpect(jsonPath("$.contenido[0].pacienteNuevo").value(false));
    }

    private void visitaAnterior(long idPaciente, String estado, int idCitaAnterior) {
        jdbc.update(
                """
                insert into historial_anterior (paciente_id, sede_id, fecha, estado, cita_anterior_id)
                values (?, ?, date '2024-03-10', ?, ?)
                """,
                idPaciente, idAmerica, estado, idCitaAnterior);
    }

    private org.springframework.test.web.servlet.RequestBuilder agenda() {
        return get("/api/citas")
                .param("idSede", String.valueOf(idAmerica))
                .param("desde", "2031-05-02T00:00:00Z")
                .param("hasta", "2031-05-03T00:00:00Z")
                .header(HttpHeaders.AUTHORIZATION, recepcion);
    }

    private long crearPaciente(String dni) throws Exception {
        return idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"apellidos\": \"Quispe\", \"dni\": \""
                                + dni + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long crearCita(Long idPaciente, String inicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idPodologo
                                + (idPaciente == null ? "" : ", \"idPaciente\": " + idPaciente)
                                + ", \"fechaHoraInicio\": \"" + inicio + "\", \"duracionMinutos\": 45}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static long idDe(String cuerpo) {
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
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
