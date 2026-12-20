package com.caminando.cita;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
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
 * Citas de un paciente, para su ficha (RB-23; CU-06): a diferencia de la
 * agenda, no se restringe a una sede sino al grupo de pacientes (ADR-127):
 * las de todas las sedes del grupo, y nada para quien no ve al paciente.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class CitaPacienteIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION_AMERICA = "recepcion.americaficha";
    private static final String CAJA_SIN_SEDES = "caja.ficha";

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

    private Long idAmerica;
    private Long idKids;
    private Long idEspecialistaAmerica;
    private Long idEspecialistaKids;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        Sede kids = sedes.findByCodigo("KI").orElseThrow(
                () -> new IllegalStateException("Falta la sede KI sembrada por V3."));
        idAmerica = america.getId();
        idKids = kids.getId();

        Usuario recepcion = new Usuario(RECEPCION_AMERICA, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        recepcion.getSedes().add(kids);
        usuarios.save(recepcion);

        // Sin ninguna sede asignada: no ve a ningun grupo de pacientes (ADR-127).
        Usuario caja = new Usuario(CAJA_SIN_SEDES, passwordEncoder.encode(CONTRASENA), true);
        caja.getRoles().add(roles.findByNombre(RolSistema.CAJA.nombre()).orElseThrow());
        usuarios.save(caja);

        idEspecialistaAmerica = idDelEspecialistaCreado("especialista.am.ficha", america);
        idEspecialistaKids = idDelEspecialistaCreado("especialista.ki.ficha", kids);
    }

    private long idDelEspecialistaCreado(String identificadorAcceso, Sede sede) {
        Usuario cuenta = new Usuario(identificadorAcceso, passwordEncoder.encode(CONTRASENA), true);
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);

        Especialista especialista = new Especialista(cuenta);
        especialista.getSedes().add(sede);
        especialistas.save(especialista);
        return especialista.getId();
    }

    @Test
    void listaLasCitasDelPacienteDeTodasLasSedes() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion, idAmerica);
        idDeLaCitaCreada(autorizacion, idAmerica, idEspecialistaAmerica, idPaciente, "2031-03-01T21:00:00Z");
        idDeLaCitaCreada(autorizacion, idKids, idEspecialistaKids, idPaciente, "2031-03-15T21:00:00Z");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                // Mas reciente primero.
                .andExpect(jsonPath("$.contenido[0].sede.codigo").value("KI"))
                .andExpect(jsonPath("$.contenido[1].sede.codigo").value("AM"));
    }

    @Test
    void unUsuarioSinSedesNoVeLasCitasDelPaciente() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION_AMERICA), idAmerica);
        idDeLaCitaCreada(
                autorizacion(RECEPCION_AMERICA), idAmerica, idEspecialistaAmerica, idPaciente, "2031-03-01T21:00:00Z");

        // Sin sedes no ve a ningun grupo (ADR-127): el paciente no existe para el.
        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA_SIN_SEDES)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    @Test
    void unPacienteSinCitasDevuelveUnaPaginaVacia() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION_AMERICA), idAmerica);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void exigeAutenticacion() throws Exception {
        mockMvc.perform(get(ruta(1L))).andExpect(status().isUnauthorized());
    }

    private static String ruta(long idPaciente) {
        return "/api/pacientes/" + idPaciente + "/citas";
    }

    private long idDeLaCitaCreada(
            String autorizacion, long idSede, long idEspecialista, long idPaciente, String fechaHoraInicio)
            throws Exception {
        String cuerpo = mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idSede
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

    private long idDelPacienteCreado(String autorizacion, long idSede) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idSede + "}"))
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
