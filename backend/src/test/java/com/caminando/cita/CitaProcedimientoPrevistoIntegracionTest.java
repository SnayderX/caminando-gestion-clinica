package com.caminando.cita;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialidadRepository;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.repository.ProcedimientoRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Procedimiento previsto al agendar (ADR-103, que cambia ADR-099): Recepcion
 * lo guarda en la cita, opcional, de la especialidad del especialista; se ve
 * en el detalle y en los listados, y el especialista lo confirma o cambia en
 * la atencion.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class CitaProcedimientoPrevistoIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.previsto";
    private static final String PODOLOGO = "podologo.previsto";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private EspecialidadRepository especialidades;

    @Autowired
    private EspecialistaRepository especialistas;

    @Autowired
    private ProcedimientoRepository procedimientos;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idPodologo;
    private Long idPaciente;
    private Long idQuiropodia;
    private Long idDeFisioterapia;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();
        Especialidad podologia = especialidad("Podología");
        Especialidad fisioterapia = especialidad("Terapia general");

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario cuenta = new Usuario(PODOLOGO, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        podologo.getEspecialidades().add(podologia);
        idPodologo = especialistas.save(podologo).getId();

        Procedimiento quiropodia = new Procedimiento("Quiropodia", podologia);
        quiropodia.setDuracionSugeridaMinutos(45);
        idQuiropodia = procedimientos.save(quiropodia).getId();
        idDeFisioterapia = procedimientos.save(new Procedimiento("Electroterapia", fisioterapia)).getId();

        idPaciente = Long.parseLong(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void recepcionGuardaElProcedimientoPrevistoYSeVeEnDetalleYListados() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = Long.parseLong(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita("2031-03-02T14:00:00Z", idQuiropodia)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.procedimientoPrevisto.id").value(idQuiropodia))
                .andExpect(jsonPath("$.procedimientoPrevisto.nombre").value("Quiropodia"))
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));

        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procedimientoPrevisto.nombre").value("Quiropodia"));
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/citas").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].procedimientoPrevisto.nombre").value("Quiropodia"));

        // Sigue siendo opcional: sin el, la cita se crea igual.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita("2031-03-03T14:00:00Z", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.procedimientoPrevisto").doesNotExist());

        // Al reprogramar se puede cambiar o quitar.
        mockMvc.perform(put("/api/citas/" + idCita)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idPodologo + ", \"fechaHoraInicio\": \"2031-03-04T14:00:00Z\","
                                + " \"duracionMinutos\": 30, \"motivoCambio\": \"El paciente pidió otro día\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procedimientoPrevisto").doesNotExist());
    }

    @Test
    void elProcedimientoPrevistoDebeSerDeLaEspecialidadDelEspecialista() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita("2031-03-02T14:00:00Z", idDeFisioterapia)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("procedimiento_no_aplicable"));
    }

    @Test
    void laCitaDeBiomecanicaSeVeEnLaAgendaDeTodasLasSedesDelPodologo() throws Exception {
        // Reunion del 2026-09-04 (bloque 10): el podologo trabaja en America y
        // Kids y hace Biomecanica; una cita de Kids con procedimiento previsto de
        // Biomecanica se dibuja tambien en la agenda de America, en su columna.
        Sede kids = sedes.findByCodigo("KI").orElseThrow();
        Especialista podologo = especialistas.findConDetalleById(idPodologo).orElseThrow();
        podologo.getSedes().add(kids);
        podologo.getEspecialidades().add(especialidad("Biomecánica"));
        especialistas.save(podologo);
        long idEstudio = procedimientos.save(new Procedimiento("Estudio biomecánico", especialidad("Biomecánica"))).getId();

        Usuario administrador = new Usuario("administrador.previsto", passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);
        String admin = autorizacion("administrador.previsto");

        String enKids = "{\"idSede\": " + kids.getId() + ", \"idEspecialista\": " + idPodologo
                + ", \"idPaciente\": " + idPaciente + ", \"fechaHoraInicio\": \"%s\", \"duracionMinutos\": 45%s}";
        long idBiomecanica = Long.parseLong(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(enKids, "2031-04-01T21:00:00Z", ", \"idProcedimientoPrevisto\": " + idEstudio)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()
                .replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(enKids, "2031-04-01T23:00:00Z", "")))
                .andExpect(status().isCreated());

        // Recepcion de America ve la de Biomecanica (con su sede real, Kids) y no la otra de Kids.
        mockMvc.perform(get("/api/citas")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", "2031-04-01T12:00:00Z")
                        .param("hasta", "2031-04-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(idBiomecanica))
                .andExpect(jsonPath("$.contenido[0].sede.codigo").value("KI"))
                .andExpect(jsonPath("$.contenido[0].procedimientoPrevisto.nombre").value("Estudio biomecánico"));
        // Y como sale en su agenda, abre su detalle y su historial.
        mockMvc.perform(get("/api/citas/" + idBiomecanica).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/" + idBiomecanica + "/historial")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk());

        // En la agenda de Kids estan las dos, como siempre.
        mockMvc.perform(get("/api/citas")
                        .param("idSede", String.valueOf(kids.getId()))
                        .param("desde", "2031-04-01T12:00:00Z")
                        .param("hasta", "2031-04-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(2));

        // Si el podologo deja de trabajar en America, su cita de Biomecanica ya no sale alli.
        podologo.getSedes().removeIf(sede -> sede.getId().equals(idAmerica));
        especialistas.save(podologo);
        mockMvc.perform(get("/api/citas")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", "2031-04-01T12:00:00Z")
                        .param("hasta", "2031-04-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(0));
    }

    private String cita(String inicio, Long idProcedimientoPrevisto) {
        return "{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idPodologo + ", \"idPaciente\": " + idPaciente
                + ", \"fechaHoraInicio\": \"" + inicio + "\", \"duracionMinutos\": 45"
                + (idProcedimientoPrevisto == null ? "" : ", \"idProcedimientoPrevisto\": " + idProcedimientoPrevisto)
                + "}";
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
