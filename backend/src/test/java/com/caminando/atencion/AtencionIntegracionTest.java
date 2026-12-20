package com.caminando.atencion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * API de la atencion de una cita, de extremo a extremo (RF-10; CU-10,
 * ADR-037). El registro y su efecto sobre el estado de la cita ya se cubren
 * en {@code CitaIntegracionTest}; aqui se cubre lo propio de este
 * controlador: la regla por rol con su codigo, y la consulta cuando todavia
 * no hay atencion registrada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class AtencionIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.atencion";
    private static final String ADMINISTRADOR = "administrador.atencion";
    private static final String ESPECIALISTA_USUARIO = "especialista.atencion";
    private static final String CAJA_USUARIO = "caja.atencion";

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
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idEspecialista;
    private Long idPaciente;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        idAmerica = america.getId();

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        Usuario caja = new Usuario(CAJA_USUARIO, passwordEncoder.encode(CONTRASENA), true);
        caja.getRoles().add(roles.findByNombre(RolSistema.CAJA.nombre()).orElseThrow());
        caja.getSedes().add(america);
        usuarios.save(caja);

        Usuario cuentaEspecialista = new Usuario(ESPECIALISTA_USUARIO, passwordEncoder.encode(CONTRASENA), true);
        cuentaEspecialista.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaEspecialista);

        Especialista especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialistas.save(especialista);
        idEspecialista = especialista.getId();

        Paciente paciente = new Paciente("AM-000001", america);
        pacientes.save(paciente);
        idPaciente = paciente.getId();
    }

    @Test
    void elEspecialistaRegistraLaAtencion() throws Exception {
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION));

        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Sin novedad.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.idCita").value(idCita))
                .andExpect(jsonPath("$.observacion").value("Sin novedad."))
                .andExpect(jsonPath("$.registradaEn").isNotEmpty());
    }

    /**
     * El especialista no siempre esta usando la aplicacion: Recepcion y
     * Administracion tambien pueden registrar la atencion (nota de dominio
     * "Actores"). El efecto sobre el estado de la cita y la auditoria de
     * quien la registro se cubren en {@code CitaIntegracionTest}; aqui solo
     * la regla por rol.
     */
    @Test
    void recepcionYAdministracionTambienPuedenRegistrar() throws Exception {
        mockMvc.perform(post(ruta(idDeLaCitaCreada(autorizacion(RECEPCION), "2031-02-02T14:00:00Z")))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(post(ruta(idDeLaCitaCreada(autorizacion(RECEPCION), "2031-02-02T15:00:00Z")))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void unRolSinAccesoNoPuedeRegistrar() throws Exception {
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION));

        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    @Test
    void consultarUnaCitaSinAtencionDevuelveNoEncontrada() throws Exception {
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION));

        mockMvc.perform(get(ruta(idCita)).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("atencion_no_encontrada"));
    }

    @Test
    void consultarSinAutenticacionDevuelveNoAutenticado() throws Exception {
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION));

        mockMvc.perform(get(ruta(idCita)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"));
    }

    private static String ruta(long idCita) {
        return "/api/citas/" + idCita + "/atencion";
    }

    private long idDeLaCitaCreada(String autorizacion) throws Exception {
        return idDeLaCitaCreada(autorizacion, "2031-02-02T14:00:00Z");
    }

    private long idDeLaCitaCreada(String autorizacion, String fechaHoraInicio) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica
                                + ", \"idEspecialista\": " + idEspecialista
                                + ", \"idPaciente\": " + idPaciente
                                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                                + ", \"duracionMinutos\": 30}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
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
