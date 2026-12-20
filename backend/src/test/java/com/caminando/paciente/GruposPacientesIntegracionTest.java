package com.caminando.paciente;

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
 * Grupos de pacientes (ADR-127): America y Kids comparten pacientes y Larco no
 * ve a ninguno de los dos, ni ellos a los de Larco. El DNI es unico dentro de
 * cada grupo, el especialista ve los grupos de las sedes donde atiende, una
 * cita de Biomecanica de otro grupo se ve como ocupacion sin paciente y el
 * grupo de una sede nueva se elige al crearla.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class GruposPacientesIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.grupos";
    private static final String RECEPCION_AMERICA = "recepcion.america.grupos";
    private static final String RECEPCION_LARCO = "recepcion.larco.grupos";
    private static final String PODOLOGO = "podologo.grupos";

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
    private Long idKids;
    private Long idLarco;
    private Long idPodologo;
    private Long idEstudioBiomecanico;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        Sede larco = sedes.findByCodigo("LA").orElseThrow();
        idAmerica = america.getId();
        idKids = sedes.findByCodigo("KI").orElseThrow().getId();
        idLarco = larco.getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);
        usuarios.save(recepcion(RECEPCION_AMERICA, america));
        usuarios.save(recepcion(RECEPCION_LARCO, larco));

        // Un podologo que atiende en America y en Larco, y hace Biomecanica (ADR-106).
        Usuario cuenta = new Usuario(PODOLOGO, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        podologo.getSedes().add(larco);
        podologo.getEspecialidades().add(especialidad("Podología"));
        podologo.getEspecialidades().add(especialidad("Biomecánica"));
        idPodologo = especialistas.save(podologo).getId();
        idEstudioBiomecanico = procedimientos
                .save(new Procedimiento("Estudio biomecánico", especialidad("Biomecánica")))
                .getId();
    }

    @Test
    void lasSedesSembradasAgrupanAmericaYKidsYDejanALarcoSola() throws Exception {
        String admin = autorizacion(ADMINISTRADOR);

        mockMvc.perform(get("/api/sedes/" + idAmerica).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compartePacientesCon.length()").value(1))
                .andExpect(jsonPath("$.compartePacientesCon[0].codigo").value("KI"));
        mockMvc.perform(get("/api/sedes/" + idLarco).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compartePacientesCon").isEmpty());
    }

    @Test
    void elDniEsUnicoDentroDelGrupoPeroSePuedeRepetirEnOtro() throws Exception {
        String admin = autorizacion(ADMINISTRADOR);
        crearPaciente(admin, idAmerica, "40000001");

        // Larco registra a la misma persona sin saber que es paciente de America.
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta(idLarco, "40000001")))
                .andExpect(status().isCreated());
        // Kids comparte pacientes con America: alli el DNI ya esta tomado.
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta(idKids, "40000001")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dni_duplicado"));
    }

    @Test
    void recepcionDeLarcoNoVeANingunPacienteDeAmericaPorNingunCamino() throws Exception {
        long idPaciente = crearPaciente(autorizacion(RECEPCION_AMERICA), idAmerica, "40000002");
        String larco = autorizacion(RECEPCION_LARCO);

        mockMvc.perform(get("/api/pacientes").param("busqueda", "40000002").header(HttpHeaders.AUTHORIZATION, larco))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));
        for (String ruta : new String[] {
            "/api/pacientes/" + idPaciente,
            "/api/pacientes/" + idPaciente + "/historia-clinica",
            "/api/pacientes/" + idPaciente + "/citas",
            "/api/pacientes/" + idPaciente + "/historia-clinica/documentos",
            "/api/pacientes/" + idPaciente + "/paquetes",
            "/api/pacientes/" + idPaciente + "/recordatorios"
        }) {
            mockMvc.perform(get(ruta).header(HttpHeaders.AUTHORIZATION, larco))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
        }
        // Tampoco puede agendarlo: para Larco ese paciente no existe.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, larco)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(idLarco, idPaciente, "2031-05-01T21:00:00Z", null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    @Test
    void niElAdministradorAgendaEnLarcoAUnPacienteDeAmerica() throws Exception {
        String admin = autorizacion(ADMINISTRADOR);
        long idPaciente = crearPaciente(admin, idAmerica, "40000003");

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(idLarco, idPaciente, "2031-05-01T21:00:00Z", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("paciente_de_otro_grupo"));

        // Ni asignandoselo a una cita Disponible de Larco.
        long idDisponible = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(idLarco, null, "2031-05-01T11:00:00Z", null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(put("/api/citas/" + idDisponible + "/asignar")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPaciente\": " + idPaciente + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("paciente_de_otro_grupo"));
    }

    @Test
    void laCitaDeBiomecanicaDeAmericaSeVeEnLarcoComoOcupacionSinPaciente() throws Exception {
        String admin = autorizacion(ADMINISTRADOR);
        long idPaciente = crearPaciente(admin, idAmerica, "40000004");
        long idCita = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(idAmerica, idPaciente, "2031-05-02T21:00:00Z", idEstudioBiomecanico)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());

        // En la agenda de Larco esta, para no agendarle encima al podologo, pero sin paciente.
        String larco = autorizacion(RECEPCION_LARCO);
        mockMvc.perform(agendaDelDia(idLarco, larco))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(idCita))
                .andExpect(jsonPath("$.contenido[0].sede.codigo").value("AM"))
                .andExpect(jsonPath("$.contenido[0].pacienteVisible").value(false))
                .andExpect(jsonPath("$.contenido[0].paciente").doesNotExist())
                .andExpect(jsonPath("$.contenido[0].motivo").doesNotExist());
        // Y abrirla no la muestra.
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, larco))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("cita_no_encontrada"));

        // America la ve completa.
        mockMvc.perform(agendaDelDia(idAmerica, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].pacienteVisible").value(true))
                .andExpect(jsonPath("$.contenido[0].paciente.id").value(idPaciente));
    }

    @Test
    void elEspecialistaQueAtiendeEnLosDosGruposVeALosPacientesDeAmbos() throws Exception {
        String admin = autorizacion(ADMINISTRADOR);
        crearPaciente(admin, idAmerica, "40000005");
        crearPaciente(admin, idLarco, "40000006");

        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", "4000000")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));
    }

    @Test
    void unaSedeNuevaEligeConQuienCompartePacientes() throws Exception {
        String admin = autorizacion(ADMINISTRADOR);
        long idNueva = idDe(mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"SN\", \"nombre\": \"San Andrés\", \"idSedeQueComparte\": " + idLarco + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.compartePacientesCon.length()").value(1))
                .andExpect(jsonPath("$.compartePacientesCon[0].codigo").value("LA"))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(get("/api/sedes/" + idLarco).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.compartePacientesCon[0].codigo").value("SN"));

        // Recepcion de la sede nueva ve a los pacientes de Larco y no a los de America.
        usuarios.save(recepcion("recepcion.sanandres.grupos", sedes.findById(idNueva).orElseThrow()));
        crearPaciente(admin, idLarco, "40000007");
        crearPaciente(admin, idAmerica, "40000008");
        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", "4000000")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("recepcion.sanandres.grupos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].sedeRegistro.codigo").value("LA"));

        // Sin indicar con quien comparte, no comparte con nadie.
        mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"SO\", \"nombre\": \"Sola\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.compartePacientesCon").isEmpty());
    }

    // --- Ayudas ---

    private Usuario recepcion(String identificador, Sede sede) {
        Usuario recepcion = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(sede);
        return recepcion;
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    private static String alta(Long idSede, String dni) {
        return "{\"idSedeRegistro\": " + idSede + ", \"apellidos\": \"Quispe\", \"dni\": \"" + dni + "\"}";
    }

    private String cita(Long idSede, Long idPaciente, String inicio, Long idProcedimientoPrevisto) {
        return "{\"idSede\": " + idSede + ", \"idEspecialista\": " + idPodologo
                + (idPaciente == null ? "" : ", \"idPaciente\": " + idPaciente)
                + ", \"fechaHoraInicio\": \"" + inicio + "\", \"duracionMinutos\": 45"
                + (idProcedimientoPrevisto == null ? "" : ", \"idProcedimientoPrevisto\": " + idProcedimientoPrevisto)
                + "}";
    }

    private org.springframework.test.web.servlet.RequestBuilder agendaDelDia(Long idSede, String autorizacion) {
        return get("/api/citas")
                .param("idSede", String.valueOf(idSede))
                .param("desde", "2031-05-02T12:00:00Z")
                .param("hasta", "2031-05-03T12:00:00Z")
                .header(HttpHeaders.AUTHORIZATION, autorizacion);
    }

    private long crearPaciente(String autorizacion, Long idSede, String dni) throws Exception {
        return idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta(idSede, dni)))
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
