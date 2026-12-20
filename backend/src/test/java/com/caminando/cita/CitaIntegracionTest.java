package com.caminando.cita;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoria;
import com.caminando.audit.RegistroAuditoriaRepository;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.repository.CitaRepository;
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
import java.util.List;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Assumptions;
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
 * API de citas y atenciones de extremo a extremo: estados, alcance por sede,
 * validaciones de especialista y solapamiento, y las reglas por rol de
 * RB-25 (ADR-030, ADR-031, ADR-037, RB-07, RB-09 a RB-12, RB-24).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class CitaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.citas";
    private static final String ADMINISTRADOR = "administrador.citas";
    private static final String ESPECIALISTA_USUARIO = "especialista.citas";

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
    private RegistroAuditoriaRepository auditoria;

    @Autowired
    private CitaRepository citas;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idKids;
    private Long idEspecialista;
    private Long idPaciente;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedePorCodigo("AM");
        Sede kids = sedePorCodigo("KI");
        idAmerica = america.getId();
        idKids = kids.getId();

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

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

    private Sede sedePorCodigo(String codigo) {
        return sedes.findByCodigo(codigo).orElseThrow(
                () -> new IllegalStateException("Falta la sede " + codigo + " sembrada por V3."));
    }

    // --- Alta (RF-07; CU-07) ---

    @Test
    void creaUnaCitaDisponibleSinPaciente() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.estado").value("DISPONIBLE"))
                .andExpect(jsonPath("$.paciente").doesNotExist())
                .andExpect(jsonPath("$.fechaHoraFin").value("2031-02-02T14:30:00Z"));
    }

    @Test
    void noSeAgendaConUnEspecialistaInactivo() throws Exception {
        // Desactivar la cuenta es la baja del especialista (ADR-090, ADR-094): conserva sus citas, no recibe nuevas.
        Usuario cuenta = usuarios.findConAutorizacionByIdentificadorAcceso(ESPECIALISTA_USUARIO).orElseThrow();
        cuenta.setActivo(false);
        usuarios.saveAndFlush(cuenta);

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("especialista_inactivo"));
    }

    @Test
    void creaUnaCitaPendienteConPaciente() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.paciente.id").value(idPaciente));
    }

    @Test
    void guardaElMotivoDeLaConsultaAlCrearYLoDevuelveEnLaAgenda() throws Exception {
        String token = autorizacion(RECEPCION);
        String cuerpo = "{\"idSede\": " + idAmerica
                + ", \"idEspecialista\": " + idEspecialista
                + ", \"idPaciente\": " + idPaciente
                + ", \"fechaHoraInicio\": \"2031-02-02T14:00:00Z\""
                + ", \"duracionMinutos\": 30"
                + ", \"motivo\": \"Control post-quirúrgico\"}";

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").value("Control post-quirúrgico"));

        mockMvc.perform(get("/api/citas").param("idSede", String.valueOf(idAmerica))
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].motivo").value("Control post-quirúrgico"));
    }

    @Test
    void elMotivoEsOpcionalAlCrear() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").doesNotExist());
    }

    /** Pedido de la clinica del 2026-12-12: la agenda marca con piecitos la cita del especialista que pidio el paciente. */
    @Test
    void marcaQueElPacientePidioAlEspecialistaYLoDevuelveEnLaAgenda() throws Exception {
        String token = autorizacion(RECEPCION);
        String cuerpo = cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)
                .replace("}", ", \"especialistaSolicitado\": true}");

        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especialistaSolicitado").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString());

        mockMvc.perform(get("/api/citas").param("idSede", String.valueOf(idAmerica))
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].id").value(id))
                .andExpect(jsonPath("$.contenido[0].especialistaSolicitado").value(true));

        // Sin decirlo, una cita no lo marca.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T15:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especialistaSolicitado").value(false));
    }

    @Test
    void unaCitaSinAsignarNoPuedeMarcarQueElPacientePidioAUnEspecialista() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, null, idPaciente, "2031-02-02T14:00:00Z", 30)
                                .replace("}", ", \"especialistaSolicitado\": true}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_sin_especialista"));
    }

    /** Lo que el paciente pidio se refiere al especialista de la cita: cambiarlo lo quita. */
    @Test
    void reprogramarConOtroEspecialistaQuitaLaMarcaYConElMismoLaConserva() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)
                                .replace("}", ", \"especialistaSolicitado\": true}")))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-03T21:00:00Z", 30, "Otro día")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialistaSolicitado").value(true));

        Usuario cuentaOtro = new Usuario("otro.podologo", passwordEncoder.encode(CONTRASENA), true);
        cuentaOtro.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaOtro);
        Especialista otro = new Especialista(cuentaOtro);
        otro.getSedes().add(sedePorCodigo("AM"));
        especialistas.save(otro);

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-03T21:00:00Z", 30, "Lo atiende otro")
                                .replace("\"idEspecialista\": " + idEspecialista, "\"idEspecialista\": " + otro.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialista.id").value(otro.getId()))
                .andExpect(jsonPath("$.especialistaSolicitado").value(false));

        // Si el paciente pidio al nuevo, Recepcion lo vuelve a marcar.
        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-03T21:00:00Z", 30, "Pidió a este")
                                .replace("\"idEspecialista\": " + idEspecialista, "\"idEspecialista\": " + otro.getId())
                                .replace("}", ", \"especialistaSolicitado\": true}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialistaSolicitado").value(true));
    }

    @Test
    void rechazaCrearEnUnaSedeNoAutorizada() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idKids, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void agendaConUnEspecialistaDeApoyoDeOtraSedeSinQueSeCrucenSusHorarios() throws Exception {
        // Decision del 2026-12-14: el especialista de America viene de apoyo a Kids.
        String administrador = autorizacion(ADMINISTRADOR);
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idKids, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sede.id").value(idKids))
                .andExpect(jsonPath("$.especialista.id").value(idEspecialista));

        // No puede estar a la vez en su sede: el solapamiento cuenta en todas.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_superpuesta"));
    }

    @Test
    void rechazaCitasSuperpuestasParaElMismoEspecialista() throws Exception {
        String token = autorizacion(RECEPCION);
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:00:00Z", 60)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:30:00Z", 30)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_superpuesta"));
    }

    /**
     * Cruzar citas se permite si Recepcion lo confirma (pedido de la clinica
     * del 2026-12-15): sin confirmar sigue el aviso cita_superpuesta.
     */
    @Test
    void conConfirmacionSeRegistranCitasCruzadasAlCrearReprogramarYCorrer() throws Exception {
        String token = autorizacion(RECEPCION);
        idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T14:00:00Z");

        long segunda = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)
                                .replace("}", ", \"permitirCruce\": true}")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());

        long tercera = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T16:00:00Z");
        mockMvc.perform(put("/api/citas/" + tercera)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-02T14:00:00Z", 30, "Encima")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_superpuesta"));
        mockMvc.perform(put("/api/citas/" + tercera)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-02T14:00:00Z", 30, "Encima")
                                .replace("}", ", \"permitirCruce\": true}")))
                .andExpect(status().isOk());

        long cuarta = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T15:00:00Z");
        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T15:00:00Z", -60, "Antes")))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T15:00:00Z", -60, "Antes").replace("}", ", \"permitirCruce\": true}")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/" + cuarta).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-02T14:00:00Z"));
        mockMvc.perform(get("/api/citas/" + segunda).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    // --- Citas que no ocupan su franja (reunion del 2026-10-08, ADR-121) ---

    @Test
    void seAgendaEncimaDeUnaCitaQueNoAsistio() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated());
    }

    @Test
    void unaCitaNoConfirmadaOcupaSuFranjaHastaQueSeCancela() throws Exception {
        // Ampliacion de ADR-121 (2026-12-12): dos citas futuras no se cruzan.
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);
        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"NO_CONFIRMADO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_superpuesta"));

        mockMvc.perform(put("/api/citas/" + id + "/cancelar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated());
    }

    @Test
    void unaCitaNoConfirmadaQueSeAtendioSigueOcupandoSuFranja() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);
        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"NO_CONFIRMADO\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_superpuesta"));
    }

    @Test
    void seAgendaEncimaDeUnaCitaQueQuedoSinRegistrar() throws Exception {
        String token = autorizacion(ADMINISTRADOR);
        Instant ayer = LocalDate.now(ZoneId.of("America/Lima"))
                .atStartOfDay(ZoneId.of("America/Lima"))
                .toInstant()
                .minus(1, ChronoUnit.DAYS)
                .plus(10, ChronoUnit.HOURS);
        idDeLaCitaEnFecha(token, idAmerica, idPaciente, ayer.toString());

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, ayer.toString(), 30)))
                .andExpect(status().isCreated());
    }

    // --- Terminar ahora (reunion del 2026-10-08, ADR-122) ---

    @Test
    void recepcionTerminaUnaCitaEnCursoYElRestoDeLaFranjaQuedaLibre() throws Exception {
        String token = autorizacion(ADMINISTRADOR);
        Instant inicio = Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(20, ChronoUnit.MINUTES);
        long id = idDeLaCitaEnCurso(token, inicio, 60);

        String cuerpo = mockMvc.perform(put("/api/citas/" + id + "/terminar")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String fin = cuerpo.replaceAll(".*\"fechaHoraFin\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        long duracion = Duration.between(inicio, Instant.parse(fin)).toMinutes();
        assertThat(duracion).isBetween(19L, 21L);

        // Lo que queda de la hora se agenda sin chocar.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, fin, 30)))
                .andExpect(status().isCreated());
    }

    /**
     * Registrar la atencion termina la cita a esa hora (decision del
     * 2026-12-10): de 60 minutos que empezo hace 20, queda en unos 20, y lo
     * que resta de la franja se agenda sin chocar.
     */
    @Test
    void registrarLaAtencionTerminaLaCitaEnCursoALaHoraDelRegistro() throws Exception {
        String token = autorizacion(ADMINISTRADOR);
        Instant inicio = Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(20, ChronoUnit.MINUTES);
        long id = idDeLaCitaEnCurso(token, inicio, 60);
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        String cuerpo = mockMvc.perform(get("/api/citas/" + id).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ATENDIDO"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String fin = cuerpo.replaceAll(".*\"fechaHoraFin\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        assertThat(Duration.between(inicio, Instant.parse(fin)).toMinutes()).isBetween(19L, 21L);

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, fin, 30)))
                .andExpect(status().isCreated());
    }

    /** Fuera de su franja la atencion no cambia la duracion: alargarla pisaria la siguiente. */
    @Test
    void registrarLaAtencionDeUnaCitaYaPasadaNoCambiaSuHorario() throws Exception {
        String token = autorizacion(ADMINISTRADOR);
        Instant inicio = Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(90, ChronoUnit.MINUTES);
        long id = idDeLaCitaEnCurso(token, inicio, 60);
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/citas/" + id).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.duracionMinutos").value(60));
    }

    @Test
    void unEspecialistaNoTerminaLaCitaDeOtro() throws Exception {
        Usuario otraCuenta = new Usuario("otro.especialista.citas", passwordEncoder.encode(CONTRASENA), true);
        otraCuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(otraCuenta);
        Especialista otro = new Especialista(otraCuenta);
        otro.getSedes().add(sedePorCodigo("AM"));
        especialistas.save(otro);

        long id = idDeLaCitaEnCurso(autorizacion(ADMINISTRADOR), Instant.now().minus(10, ChronoUnit.MINUTES), 60);

        mockMvc.perform(put("/api/citas/" + id + "/terminar")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("otro.especialista.citas")))
                .andExpect(status().isForbidden());
    }

    @Test
    void noSeTerminaUnaCitaQueNoEstaEnCursoNiUnaCancelada() throws Exception {
        String token = autorizacion(RECEPCION);
        long futura = idDeLaCitaCreada(token, idPaciente);
        mockMvc.perform(put("/api/citas/" + futura + "/terminar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_no_en_curso"));

        mockMvc.perform(put("/api/citas/" + futura + "/cancelar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/citas/" + futura + "/terminar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_cita_invalido"));
    }

    @Test
    void unEspecialistaNoPuedeCrearCitas() throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    // --- Ciclo de vida: asignar, atender, cancelar, no asistio (RB-09, RB-10) ---

    @Test
    void asignaUnPacienteAUnaCitaDisponibleYQuedaPendiente() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, null);

        mockMvc.perform(put("/api/citas/" + id + "/asignar")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPaciente\": " + idPaciente + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.paciente.id").value(idPaciente));
    }

    // --- Citas sin asignar: «cualquier podologo» (decision del 2026-12-10) ---

    @Test
    void unaCitaSinAsignarLaTomaElEspecialistaQueRegistraLaAtencion() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        String especialista = autorizacion(ESPECIALISTA_USUARIO);

        // Una franja libre siempre es de alguien.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, null, null, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_sin_especialista"));

        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, null, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.especialista").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString());

        // No ocupa a nadie: a esa hora se agenda otra con el especialista.
        idDeLaCitaCreada(recepcion, idPaciente);

        // Los podologos de la sede la ven en su agenda.
        mockMvc.perform(get("/api/citas/mias").header(HttpHeaders.AUTHORIZATION, especialista))
                .andExpect(jsonPath("$.contenido[?(@.id == " + id + ")]").exists());

        // Recepcion no la registra sin decir quien la atendio.
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_sin_especialista"));

        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, especialista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/citas/" + id).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estado").value("ATENDIDO"))
                .andExpect(jsonPath("$.especialista.id").value(idEspecialista));
        mockMvc.perform(get("/api/citas/" + id + "/historial").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$[0].especialistaAnterior").doesNotExist())
                .andExpect(jsonPath("$[0].especialistaNuevo.id").value(idEspecialista))
                .andExpect(jsonPath("$[0].motivo").value("La tomó al registrar la atención."));
    }

    @Test
    void recepcionAsignaUnaCitaSinAsignarAlModificarla() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, null, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-02T14:00:00Z", 30, "Lo atiende Luis")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialista.id").value(idEspecialista));
    }

    /** Antes fallaba con un error de la base (2026-12-15): solo admitia Pendiente sin especialista. */
    @Test
    void recepcionCancelaYMarcaNoAsistioEnCitasSinAsignar() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long cancelada = idDeCitaSinAsignar(recepcion, "2031-02-03T14:00:00Z");
        long inasistida = idDeCitaSinAsignar(recepcion, "2031-02-03T15:00:00Z");

        mockMvc.perform(put("/api/citas/" + cancelada + "/cancelar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"));
        mockMvc.perform(put("/api/citas/" + inasistida + "/no-asistio").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("NO_ASISTIO"));
    }

    /** Cambiar de especialista desde la agenda tambien vuelve a «cualquier podologo» (2026-12-15). */
    @Test
    void unaCitaConPacienteVuelveASinAsignarYQuedaEnSuHistorial() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(recepcion, idPaciente);
        String inicio = "2031-02-02T14:00:00Z"; // La de idDeLaCitaCreada.

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": null, \"fechaHoraInicio\": \"" + inicio
                                + "\", \"duracionMinutos\": 30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialista").doesNotExist())
                .andExpect(jsonPath("$.especialistaSolicitado").value(false));
        mockMvc.perform(get("/api/citas/" + id + "/historial").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].especialistaAnterior.id").value(idEspecialista))
                .andExpect(jsonPath("$[0].especialistaNuevo").doesNotExist());
    }

    @Test
    void unaFranjaLibreNoQuedaSinEspecialistaAlModificarla() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long franja = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, null, "2031-02-04T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(put("/api/citas/" + franja)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": null, \"fechaHoraInicio\": \"2031-02-04T14:00:00Z\", \"duracionMinutos\": 30}"))
                .andExpect(status().isBadRequest());
    }

    /** Ninguna cita entre las 00:00 y las 06:00 de Lima, ni en parte (decision del 2026-12-15). */
    @Test
    void noSeAgendaNiSeMueveUnaCitaALaMadrugada() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        // 03:00 y 05:30 de Lima; y de 23:30 a 00:30, que cruza la medianoche.
        for (String[] caso : new String[][] {
            {"2031-02-05T08:00:00Z", "30"}, {"2031-02-05T10:30:00Z", "60"}, {"2031-02-05T04:30:00Z", "60"}
        }) {
            mockMvc.perform(post("/api/citas")
                            .header(HttpHeaders.AUTHORIZATION, recepcion)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, caso[0], Integer.parseInt(caso[1]))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("cita_en_la_madrugada"));
        }
        // Desde las 06:00 si.
        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-05T11:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-05T08:00:00Z", 30, "A las 3")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_en_la_madrugada"));
        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-05T11:00:00Z", -30, "Antes")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_en_la_madrugada"));
    }

    private long idDeCitaSinAsignar(String token, String inicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, null, idPaciente, inicio, 30)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    /**
     * La interfaz solo le muestra al especialista sus citas, pero la API se
     * puede llamar a mano (consola del navegador): otro podologo de la misma
     * sede no registra la atencion de una cita que no es suya.
     */
    @Test
    void unEspecialistaNoRegistraLaAtencionDeLaCitaDeOtro() throws Exception {
        Usuario cuenta = new Usuario("otro.podologo", passwordEncoder.encode(CONTRASENA), true);
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista otro = new Especialista(cuenta);
        otro.getSedes().add(sedePorCodigo("AM"));
        especialistas.save(otro);

        long id = idDeLaCitaCreada(autorizacion(RECEPCION), idPaciente);
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("otro.podologo"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diagnostico\": \"Registrado por otro\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/citas/" + id).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    void unPodologoDeOtraSedeNoTomaLaCitaSinAsignar() throws Exception {
        Usuario cuenta = new Usuario("podologo.kids", passwordEncoder.encode(CONTRASENA), true);
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista deKids = new Especialista(cuenta);
        deKids.getSedes().add(sedePorCodigo("KI"));
        especialistas.save(deKids);

        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, null, idPaciente, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());

        mockMvc.perform(get("/api/citas/mias").header(HttpHeaders.AUTHORIZATION, autorizacion("podologo.kids")))
                .andExpect(jsonPath("$.contenido.length()").value(0));
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("podologo.kids"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void elEspecialistaRegistraLaAtencionYLaCitaQuedaAtendida() throws Exception {
        long id = idDeLaCitaCreada(autorizacion(RECEPCION), idPaciente);

        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Sin novedad.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.observacion").value("Sin novedad."))
                .andExpect(jsonPath("$.idCita").value(id));

        mockMvc.perform(get("/api/citas/" + id).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(jsonPath("$.estado").value("ATENDIDO"));
    }

    /**
     * El especialista no siempre esta usando la aplicacion: Recepcion tambien
     * puede registrar la atencion (nota de dominio "Actores"). Queda
     * auditado, porque aqui el registrante puede no ser el especialista de la
     * cita.
     */
    @Test
    void recepcionTambienPuedeRegistrarLaAtencionYQuedaAuditado() throws Exception {
        long id = idDeLaCitaCreada(autorizacion(RECEPCION), idPaciente);

        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Registrada por recepción.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.observacion").value("Registrada por recepción."));

        mockMvc.perform(get("/api/citas/" + id).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(jsonPath("$.estado").value("ATENDIDO"));

        List<RegistroAuditoria> registros =
                auditoria.findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc("CITA", id);
        assertThat(registros).hasSize(1);
        assertThat(registros.getFirst().getAccion()).isEqualTo("CITA_ATENCION_REGISTRADA");
        assertThat(registros.getFirst().getIdentificadorAcceso()).isEqualTo(RECEPCION);
    }

    @Test
    void administracionTambienPuedeRegistrarLaAtencion() throws Exception {
        long id = idDeLaCitaCreada(autorizacion(RECEPCION), idPaciente);

        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idCita").value(id));
    }

    /**
     * Recepcion sigue sujeta al alcance por sede (RB-04) al registrar la
     * atencion, igual que en el resto del ciclo de vida de la cita.
     */
    @Test
    void unaRecepcionDeOtraSedeNoPuedeRegistrarLaAtencion() throws Exception {
        Especialista entidad = especialistas.findById(idEspecialista).orElseThrow();
        entidad.getSedes().add(sedePorCodigo("KI"));
        especialistas.save(entidad);

        long id = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idKids, idPaciente, "2031-02-05T21:00:00Z");

        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)) // Solo America.
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void noSePuedeRegistrarLaAtencionDeUnaCitaDisponible() throws Exception {
        long id = idDeLaCitaCreada(autorizacion(RECEPCION), null);

        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_cita_invalido"));
    }

    @Test
    void cancelaUnaCitaPendiente() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(put("/api/citas/" + id + "/cancelar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"));
    }

    @Test
    void noSePuedeCancelarUnaCitaYaAtendida() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"));

        mockMvc.perform(put("/api/citas/" + id + "/cancelar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_cita_invalido"));
    }

    @Test
    void registraLaInasistenciaDeUnaCitaPendiente() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Llamo para avisar.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("NO_ASISTIO"))
                .andExpect(jsonPath("$.observacionInasistencia").value("Llamo para avisar."));
    }

    // --- Deshacer un «No asistio» marcado por error (decision del 2026-12-14) ---

    @Test
    void recepcionDeshaceElNoAsistioElMismoDiaYQuedaEnLaAuditoria() throws Exception {
        long id = idDeLaCitaEnCurso(
                autorizacion(ADMINISTRADOR), Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(20, ChronoUnit.MINUTES), 60);
        String recepcion = autorizacion(RECEPCION);
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Se marco por error.\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.observacionInasistencia").doesNotExist());

        var registros = auditoria.findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc("CITA", id);
        assertThat(registros.getFirst().getAccion()).isEqualTo("CITA_INASISTENCIA_DESHECHA");
        assertThat(registros.getFirst().getIdentificadorAcceso()).isEqualTo(RECEPCION);
        assertThat(registros.getFirst().getDetalle()).contains("Se marco por error.");
    }

    @Test
    void recepcionPasaAConsultaElDiaDeLaCitaSinConfirmarYLoQuita() throws Exception {
        // Pedido del 2026-12-14: «En consulta» es manual, no depende de la hora ni de la confirmacion.
        ZoneId lima = ZoneId.of("America/Lima");
        Instant hoy = LocalDate.now(lima).atStartOfDay(lima).toInstant().plus(23, ChronoUnit.HOURS);
        long id = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idAmerica, idPaciente, hoy.toString());
        String recepcion = autorizacion(RECEPCION);

        mockMvc.perform(put("/api/citas/" + id + "/en-consulta").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.confirmacion").value("PENDIENTE_CONFIRMACION"))
                .andExpect(jsonPath("$.enConsultaDesde").isNotEmpty());
        assertThat(auditoria.findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc("CITA", id).getFirst().getAccion())
                .isEqualTo("CITA_EN_CONSULTA");

        mockMvc.perform(put("/api/citas/" + id + "/en-consulta/quitar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enConsultaDesde").isEmpty());
        assertThat(auditoria.findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc("CITA", id).getFirst().getAccion())
                .isEqualTo("CITA_EN_CONSULTA_QUITADA");
    }

    @Test
    void elEspecialistaPasaASuCitaAConsultaPeroNoEnOtroDia() throws Exception {
        ZoneId lima = ZoneId.of("America/Lima");
        Instant hoy = LocalDate.now(lima).atStartOfDay(lima).toInstant().plus(23, ChronoUnit.HOURS);
        long deHoy = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idAmerica, idPaciente, hoy.toString());
        long proxima = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idAmerica, idPaciente, "2031-03-04T15:00:00Z");
        String especialista = autorizacion(ESPECIALISTA_USUARIO);

        mockMvc.perform(put("/api/citas/" + deHoy + "/en-consulta").header(HttpHeaders.AUTHORIZATION, especialista))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enConsultaDesde").isNotEmpty());
        mockMvc.perform(put("/api/citas/" + proxima + "/en-consulta").header(HttpHeaders.AUTHORIZATION, especialista))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("consulta_fuera_de_su_dia"));
    }

    @Test
    void elNoAsistioDeUnaCitaProximaSeDeshace() throws Exception {
        // Pedido del 2026-12-14: marcar por error una cita de otro dia futuro.
        long id = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idAmerica, idPaciente, "2031-03-03T15:00:00Z");
        String recepcion = autorizacion(RECEPCION);
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    void elNoAsistioDeUnDiaAnteriorNoSeDeshace() throws Exception {
        ZoneId lima = ZoneId.of("America/Lima");
        Instant ayer = LocalDate.now(lima).atStartOfDay(lima).toInstant().minus(1, ChronoUnit.DAYS).plus(10, ChronoUnit.HOURS);
        long id = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idAmerica, idPaciente, ayer.toString());
        String recepcion = autorizacion(RECEPCION);
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("inasistencia_fuera_de_plazo"));
        // Tampoco el Administrador: pasado el dia la inasistencia queda fija.
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("inasistencia_fuera_de_plazo"));
    }

    @Test
    void soloSeDeshaceUnaCitaQueNoAsistio() throws Exception {
        long id = idDeLaCitaCreada(autorizacion(RECEPCION), idPaciente);

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_cita_invalido"));
    }

    @Test
    void elEspecialistaNoDeshaceElNoAsistio() throws Exception {
        long id = idDeLaCitaEnCurso(
                autorizacion(ADMINISTRADOR), Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(20, ChronoUnit.MINUTES), 60);
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO)))
                .andExpect(status().isForbidden());
    }

    @Test
    void noSeDeshaceSiOtraCitaYaOcupoSuFranja() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        Instant inicio = Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(20, ChronoUnit.MINUTES);
        long id = idDeLaCitaEnCurso(administrador, inicio, 60);
        String recepcion = autorizacion(RECEPCION);
        mockMvc.perform(put("/api/citas/" + id + "/no-asistio").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());
        idDeLaCitaEnCurso(administrador, inicio, 60);

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio/deshacer").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_superpuesta"));
    }

    @Test
    void laInasistenciaNoRequiereObservacion() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(put("/api/citas/" + id + "/no-asistio").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("NO_ASISTIO"));
    }

    // --- Modificacion y reprogramacion (RF-09; CU-08, RB-10) ---

    @Test
    void reprogramaUnaCitaPendiente() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, "2031-02-03T21:00:00Z", 45)
                                .replace("\"idSede\": " + idAmerica + ", ", "")
                                .replace("}", ", \"motivoCambio\": \"El paciente pidió otro día\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-03T21:00:00Z"))
                .andExpect(jsonPath("$.duracionMinutos").value(45));
    }

    @Test
    void noSePuedeReprogramarUnaCitaCancelada() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);
        mockMvc.perform(put("/api/citas/" + id + "/cancelar").header(HttpHeaders.AUTHORIZATION, token));

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idEspecialista
                                + ", \"fechaHoraInicio\": \"2031-02-03T21:00:00Z\", \"duracionMinutos\": 30,"
                                + " \"motivoCambio\": \"El paciente pidió otro día\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_cita_invalido"));
    }

    // --- Mover citas: motivo, historial y bloque (reunion del 2026-10-08, ADR-124) ---

    @Test
    void reprogramarSinMotivoQuedaEnElHistorialSinMotivo() throws Exception {
        // El motivo es opcional desde el 2026-12-14 (antes obligatorio, ADR-124).
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-03T21:00:00Z", 30, "   ")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/citas/" + id + "/historial").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].motivo").doesNotExist());
    }

    @Test
    void reprogramarDejaElCambioEnElHistorialConSuMotivo() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoModificacion("2031-02-03T21:00:00Z", 45, "  El paciente viaja  ")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/citas/" + id + "/historial").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].inicioAnterior").value("2031-02-02T14:00:00Z"))
                .andExpect(jsonPath("$[0].inicioNuevo").value("2031-02-03T21:00:00Z"))
                .andExpect(jsonPath("$[0].duracionAnterior").value(30))
                .andExpect(jsonPath("$[0].duracionNueva").value(45))
                .andExpect(jsonPath("$[0].especialistaNuevo.id").value(idEspecialista))
                .andExpect(jsonPath("$[0].motivo").value("El paciente viaja"))
                .andExpect(jsonPath("$[0].realizadoPor").value(RECEPCION));
    }

    @Test
    void elHistorialDeUnaCitaDeOtraSedeNoSeVe() throws Exception {
        especialistas.findById(idEspecialista).orElseThrow().getSedes().add(sedes.findById(idKids).orElseThrow());
        long deKids = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idKids, idPaciente, "2031-02-02T14:00:00Z");

        mockMvc.perform(get("/api/citas/" + deKids + "/historial")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
        // El especialista de la cita si lo ve, aunque no figure en la sede como usuario.
        mockMvc.perform(get("/api/citas/" + deKids + "/historial")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO)))
                .andExpect(status().isOk());
    }

    @Test
    void elDetalleDeUnHuecoDeOtraSedeNoSeAbre() throws Exception {
        especialistas.findById(idEspecialista).orElseThrow().getSedes().add(sedes.findById(idKids).orElseThrow());
        long huecoEnKids = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idKids, null, "2031-02-02T14:00:00Z");

        // Sin paciente solo se ve en una agenda, y la de America no lo dibuja.
        mockMvc.perform(get("/api/citas/" + huecoEnKids).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
        // El especialista de la cita si lo abre, igual que en su agenda propia.
        mockMvc.perform(get("/api/citas/" + huecoEnKids)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO)))
                .andExpect(status().isOk());
    }

    @Test
    void elDetalleDeLaCitaDeUnPacienteDelGrupoSeAbreDesdeOtraSede() throws Exception {
        especialistas.findById(idEspecialista).orElseThrow().getSedes().add(sedes.findById(idKids).orElseThrow());
        long deKids = idDeLaCitaEnFecha(autorizacion(ADMINISTRADOR), idKids, idPaciente, "2031-02-02T14:00:00Z");

        // America y Kids comparten pacientes (ADR-127): la cita sale en la ficha del paciente.
        mockMvc.perform(get("/api/citas/" + deKids).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sede.id").value(idKids));
    }

    @Test
    void correrUnBloqueMueveLasCitasDesdeLaHoraYDejaHistorial() throws Exception {
        String token = autorizacion(RECEPCION);
        long antes = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T13:00:00Z");
        long primera = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T14:00:00Z");
        long segunda = idDeLaCitaEnFecha(token, idAmerica, null, "2031-02-02T15:00:00Z");

        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T14:00:00Z", 30, "El especialista llega tarde")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/citas/" + primera).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-02T14:30:00Z"));
        mockMvc.perform(get("/api/citas/" + segunda).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-02T15:30:00Z"));
        mockMvc.perform(get("/api/citas/" + antes).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-02T13:00:00Z"));
        mockMvc.perform(get("/api/citas/" + segunda + "/historial").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$[0].motivo").value("El especialista llega tarde"));
    }

    @Test
    void siUnaCitaDelBloqueChocaNoSeCorreNinguna() throws Exception {
        String token = autorizacion(RECEPCION);
        idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T13:30:00Z");
        long primera = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T14:00:00Z");
        long segunda = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-02-02T15:00:00Z");

        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T14:00:00Z", -15, "Se adelanta la mañana")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("citas_del_bloque_superpuestas"))
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("09:00")));

        mockMvc.perform(get("/api/citas/" + primera).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-02T14:00:00Z"));
        mockMvc.perform(get("/api/citas/" + segunda).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.fechaHoraInicio").value("2031-02-02T15:00:00Z"));
        mockMvc.perform(get("/api/citas/" + segunda + "/historial").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void correrCeroMinutosSeRechaza() throws Exception {
        String token = autorizacion(RECEPCION);
        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T14:00:00Z", 0, "Motivo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
    }

    @Test
    void elEspecialistaNoCorreCitas() throws Exception {
        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T14:00:00Z", 30, "Motivo")))
                .andExpect(status().isForbidden());
    }

    @Test
    void noSeCorrenCitasDeUnaSedeSinAcceso() throws Exception {
        mockMvc.perform(put("/api/citas/correr")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCorrer("2031-02-02T14:00:00Z", 30, "Motivo")
                                .replace("\"idSede\": " + idAmerica, "\"idSede\": " + idKids)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    // --- Agenda y citas propias (RB-07, RB-25) ---

    // --- Confirmacion de citas (reunion con el cliente del 2026-09-04; toda
    // cita Pendiente se confirma desde la decision del 2026-12-14) ---

    @Test
    void todaCitaPendienteNacePorConfirmarAunqueSeaCercana() throws Exception {
        String token = autorizacion(RECEPCION);
        String lejana = aLasTresDeLaTarde(10).toString();
        String cercana = aLasTresDeLaTarde(3).toString();

        long idLejana = idDeLaCitaEnFecha(token, idAmerica, idPaciente, lejana);
        mockMvc.perform(get("/api/citas/" + idLejana).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.confirmacion").value("PENDIENTE_CONFIRMACION"));

        long idCercana = idDeLaCitaEnFecha(token, idAmerica, idPaciente, cercana);
        mockMvc.perform(get("/api/citas/" + idCercana).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.confirmacion").value("PENDIENTE_CONFIRMACION"));

        // Una franja Disponible no tiene a quien confirmar; al asignarle paciente, si.
        long idLibre = idDeLaCitaEnFecha(token, idAmerica, null, aLasTresDeLaTarde(12).toString());
        mockMvc.perform(get("/api/citas/" + idLibre).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.confirmacion").doesNotExist());
        mockMvc.perform(put("/api/citas/" + idLibre + "/asignar")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPaciente\": " + idPaciente + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacion").value("PENDIENTE_CONFIRMACION"));
    }

    @Test
    void recepcionConfirmaONoConfirmaAManoYLaCitaSigueAtendible() throws Exception {
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaEnFecha(token, idAmerica, idPaciente, aLasTresDeLaTarde(10).toString());

        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"NO_CONFIRMADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.confirmacion").value("NO_CONFIRMADO"));

        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"CONFIRMADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacion").value("CONFIRMADO"));

        // Volver a "pendiente de confirmacion" no es una llamada que se registre.
        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"PENDIENTE_CONFIRMACION\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("confirmacion_no_aplicable"));

        // Sin confirmar tambien se atiende (la confirmacion solo informa).
        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"NO_CONFIRMADO\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/citas/" + id + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void unaCitaCercanaSeConfirmaYElEspecialistaNoLaRegistra() throws Exception {
        String token = autorizacion(RECEPCION);
        long cercana = idDeLaCitaEnFecha(token, idAmerica, idPaciente, aLasTresDeLaTarde(2).toString());
        long lejana = idDeLaCitaEnFecha(token, idAmerica, idPaciente, aLasTresDeLaTarde(9).toString());

        mockMvc.perform(put("/api/citas/" + cercana + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"CONFIRMADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacion").value("CONFIRMADO"));

        mockMvc.perform(put("/api/citas/" + lejana + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"CONFIRMADO\"}"))
                .andExpect(status().isForbidden());

        // Reprogramar reinicia la confirmacion: lo confirmado era otro dia.
        mockMvc.perform(put("/api/citas/" + lejana + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"CONFIRMADO\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/citas/" + lejana)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente,
                                        aLasTresDeLaTarde(20).toString(), 30)
                                .replace("\"idSede\": " + idAmerica + ", ", "")
                                .replace("}", ", \"motivoCambio\": \"El paciente pidió otro día\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacion").value("PENDIENTE_CONFIRMACION"));
    }

    /**
     * Cambiar solo de especialista, a la misma hora, no borra la confirmacion
     * (queja de la clinica del 2026-12-16): el paciente confirmo ese momento.
     */
    @Test
    void cambiarSoloDeEspecialistaConservaLaConfirmacion() throws Exception {
        String token = autorizacion(RECEPCION);
        String inicio = aLasTresDeLaTarde(9).toString();
        long id = idDeLaCitaEnFecha(token, idAmerica, idPaciente, inicio);
        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"CONFIRMADO\"}"))
                .andExpect(status().isOk());

        Usuario cuentaOtro = new Usuario("otro.podologo.confirmacion", passwordEncoder.encode(CONTRASENA), true);
        cuentaOtro.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaOtro);
        Especialista otro = new Especialista(cuentaOtro);
        otro.getSedes().add(sedePorCodigo("AM"));
        especialistas.save(otro);

        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, otro.getId(), idPaciente, inicio, 30)
                                .replace("\"idSede\": " + idAmerica + ", ", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialista.id").value(otro.getId()))
                .andExpect(jsonPath("$.confirmacion").value("CONFIRMADO"));
    }

    @Test
    void unaCitaPendienteQueNacioSinConfirmacionTambienSeConfirma() throws Exception {
        // Las Pendientes anteriores al 2026-12-14 se quedan sin marca, pero se confirman igual.
        String token = autorizacion(RECEPCION);
        long id = idDeLaCitaEnFecha(token, idAmerica, idPaciente, aLasTresDeLaTarde(2).toString());
        Cita cita = citas.findById(id).orElseThrow();
        cita.setConfirmacion(null);
        citas.save(cita);

        mockMvc.perform(put("/api/citas/" + id + "/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmacion\": \"CONFIRMADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacion").value("CONFIRMADO"));
    }

    // --- Agenda del especialista en todas sus sedes (reunion con el cliente del 2026-09-04) ---

    @Test
    void laAgendaDelEspecialistaCubreTodasSusSedesYOcultaElPacienteDeLasAjenas() throws Exception {
        // El especialista tambien trabaja en Kids (RB-05).
        Especialista entidad = especialistas.findById(idEspecialista).orElseThrow();
        entidad.getSedes().add(sedePorCodigo("KI"));
        especialistas.save(entidad);

        String recepcion = autorizacion(RECEPCION); // Solo America.
        String administrador = autorizacion(ADMINISTRADOR);
        long enAmerica = idDeLaCitaEnFecha(recepcion, idAmerica, idPaciente, "2031-06-01T20:00:00Z");
        long enKids = idDeLaCitaEnFecha(administrador, idKids, idPaciente, "2031-06-01T22:00:00Z");
        idDeLaCitaEnFecha(administrador, idKids, null, "2031-06-02T22:00:00Z"); // Otro dia: fuera.

        mockMvc.perform(get("/api/citas/agenda-especialista")
                        .param("idEspecialista", String.valueOf(idEspecialista))
                        .param("desde", "2031-06-01T12:00:00Z")
                        .param("hasta", "2031-06-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialista.id").value(idEspecialista))
                .andExpect(jsonPath("$.sedes.length()").value(2))
                .andExpect(jsonPath("$.citas.length()").value(2))
                .andExpect(jsonPath("$.citas[0].id").value(enAmerica))
                .andExpect(jsonPath("$.citas[0].pacienteVisible").value(true))
                .andExpect(jsonPath("$.citas[0].paciente.codigo").value("AM-000001"))
                .andExpect(jsonPath("$.citas[1].id").value(enKids))
                .andExpect(jsonPath("$.citas[1].sede.codigo").value("KI"))
                .andExpect(jsonPath("$.citas[1].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.citas[1].pacienteVisible").value(false))
                .andExpect(jsonPath("$.citas[1].paciente").doesNotExist());

        // El Administrador opera en todas las sedes (ADR-055): ve a los dos pacientes.
        mockMvc.perform(get("/api/citas/agenda-especialista")
                        .param("idEspecialista", String.valueOf(idEspecialista))
                        .param("desde", "2031-06-01T12:00:00Z")
                        .param("hasta", "2031-06-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citas[1].pacienteVisible").value(true))
                .andExpect(jsonPath("$.citas[1].paciente.codigo").value("AM-000001"));
    }

    @Test
    void laAgendaDeUnEspecialistaSinSedeEnComunEstaFueraDeAlcance() throws Exception {
        // El especialista pasa a trabajar solo en Kids; Recepcion solo tiene America.
        Especialista entidad = especialistas.findById(idEspecialista).orElseThrow();
        entidad.getSedes().clear();
        entidad.getSedes().add(sedePorCodigo("KI"));
        especialistas.save(entidad);

        mockMvc.perform(get("/api/citas/agenda-especialista")
                        .param("idEspecialista", String.valueOf(idEspecialista))
                        .param("desde", "2031-06-01T12:00:00Z")
                        .param("hasta", "2031-06-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));

        // El Especialista no gestiona la agenda (RB-25).
        mockMvc.perform(get("/api/citas/agenda-especialista")
                        .param("idEspecialista", String.valueOf(idEspecialista))
                        .param("desde", "2031-06-01T12:00:00Z")
                        .param("hasta", "2031-06-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO)))
                .andExpect(status().isForbidden());
    }

    @Test
    void laAgendaDeUnaSedeExigeElParametroDeSede() throws Exception {
        mockMvc.perform(get("/api/citas").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listaLaAgendaDeLaSede() throws Exception {
        String token = autorizacion(RECEPCION);
        idDeLaCitaCreada(token, idPaciente);

        mockMvc.perform(get("/api/citas").param("idSede", String.valueOf(idAmerica))
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void elEspecialistaConsultaSusPropiasCitas() throws Exception {
        idDeLaCitaCreada(autorizacion(RECEPCION), idPaciente);

        mockMvc.perform(get("/api/citas/mias").header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void unUsuarioSinEspecialistaVinculadoNoTieneCitasPropias() throws Exception {
        mockMvc.perform(get("/api/citas/mias").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    // --- Resumen del dia, para los indicadores de Inicio (RB-09) ---

    @Test
    void elResumenDelDiaCuentaLasCitasPorEstadoEnElRangoIndicado() throws Exception {
        String token = autorizacion(RECEPCION);

        idDeLaCitaEnFecha(token, idAmerica, null, "2031-04-01T20:00:00Z"); // Disponible
        idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-04-01T21:00:00Z"); // Pendiente
        long atendida = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-04-01T22:00:00Z");
        mockMvc.perform(post("/api/citas/" + atendida + "/atencion")
                .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"));
        long cancelada = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-04-01T23:00:00Z");
        mockMvc.perform(put("/api/citas/" + cancelada + "/cancelar").header(HttpHeaders.AUTHORIZATION, token));
        long noAsistio = idDeLaCitaEnFecha(token, idAmerica, idPaciente, "2031-04-01T23:30:00Z");
        mockMvc.perform(put("/api/citas/" + noAsistio + "/no-asistio").header(HttpHeaders.AUTHORIZATION, token));

        // Fuera del rango que se va a consultar: no debe contarse.
        idDeLaCitaEnFecha(token, idAmerica, null, "2031-04-02T20:00:00Z");

        mockMvc.perform(get("/api/citas/resumen-del-dia")
                        .param("desde", "2031-04-01T12:00:00Z")
                        .param("hasta", "2031-04-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado.length()").value(5))
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'DISPONIBLE')].total").value(1))
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'PENDIENTE')].total").value(1))
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'ATENDIDO')].total").value(1))
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'CANCELADO')].total").value(1))
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'NO_ASISTIO')].total").value(1));
    }

    @Test
    void elResumenDelDiaCombinaTodasLasSedesDelUsuarioYSoloLasSuyas() throws Exception {
        // El especialista tambien trabaja en Kids para esta prueba (RB-05).
        Especialista entidad = especialistas.findById(idEspecialista).orElseThrow();
        entidad.getSedes().add(sedePorCodigo("KI"));
        especialistas.save(entidad);

        String recepcion = autorizacion(RECEPCION); // Solo America.
        String administrador = autorizacion(ADMINISTRADOR); // Sin sedes propias: todas (ADR-055).
        idDeLaCitaEnFecha(recepcion, idAmerica, null, "2031-05-01T20:00:00Z");
        idDeLaCitaEnFecha(administrador, idKids, null, "2031-05-01T21:00:00Z");

        mockMvc.perform(get("/api/citas/resumen-del-dia")
                        .param("desde", "2031-05-01T12:00:00Z")
                        .param("hasta", "2031-05-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'DISPONIBLE')].total").value(2));

        mockMvc.perform(get("/api/citas/resumen-del-dia")
                        .param("desde", "2031-05-01T12:00:00Z")
                        .param("hasta", "2031-05-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'DISPONIBLE')].total").value(1));
    }

    @Test
    void elResumenDelDiaConIdSedeFiltraSoloEsaSede() throws Exception {
        // El especialista tambien trabaja en Kids para esta prueba (RB-05).
        Especialista entidad = especialistas.findById(idEspecialista).orElseThrow();
        entidad.getSedes().add(sedePorCodigo("KI"));
        especialistas.save(entidad);

        String administrador = autorizacion(ADMINISTRADOR); // Todas las sedes (ADR-055).
        idDeLaCitaEnFecha(administrador, idAmerica, null, "2031-05-03T20:00:00Z");
        idDeLaCitaEnFecha(administrador, idKids, null, "2031-05-03T21:00:00Z");
        idDeLaCitaEnFecha(administrador, idKids, null, "2031-05-03T22:00:00Z");

        mockMvc.perform(get("/api/citas/resumen-del-dia")
                        .param("idSede", String.valueOf(idKids))
                        .param("desde", "2031-05-03T12:00:00Z")
                        .param("hasta", "2031-05-04T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'DISPONIBLE')].total").value(2));
    }

    @Test
    void elResumenDelDiaConIdSedeFueraDeAlcanceDevuelve403() throws Exception {
        mockMvc.perform(get("/api/citas/resumen-del-dia")
                        .param("idSede", String.valueOf(idKids)) // Recepcion solo tiene America.
                        .param("desde", "2031-05-03T12:00:00Z")
                        .param("hasta", "2031-05-04T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void elResumenPropioDelDiaCuentaSoloLasCitasDelEspecialista() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        idDeLaCitaEnFecha(recepcion, idAmerica, idPaciente, "2031-06-01T20:00:00Z");
        idDeLaCitaEnFecha(recepcion, idAmerica, idPaciente, "2031-06-01T22:00:00Z");

        mockMvc.perform(get("/api/citas/mias/resumen-del-dia")
                        .param("desde", "2031-06-01T12:00:00Z")
                        .param("hasta", "2031-06-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_USUARIO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado[?(@.estado == 'PENDIENTE')].total").value(2));
    }

    @Test
    void unUsuarioSinEspecialistaVinculadoTieneResumenPropioVacio() throws Exception {
        mockMvc.perform(get("/api/citas/mias/resumen-del-dia")
                        .param("desde", "2031-06-01T12:00:00Z")
                        .param("hasta", "2031-06-02T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado").isEmpty());
    }

    // --- Errores ---

    @Test
    void laCitaInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/citas/999999").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("cita_no_encontrada"));
    }

    @Test
    void sinAutenticacionLaApiDeCitasResponde401() throws Exception {
        mockMvc.perform(get("/api/citas").param("idSede", String.valueOf(idAmerica)))
                .andExpect(status().isUnauthorized());
    }

    // --- Dia anterior a hoy (RB-35) ---

    @Test
    void recepcionNoAgendaNiReprogramaEnUnDiaAnteriorAHoyPeroSiHorasAnterioresDelMismoDia() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        ZoneId zona = ZoneId.of("America/Lima");
        Instant hoyALas0 = LocalDate.now(zona).atStartOfDay(zona).toInstant();
        Instant ayer = hoyALas0.minus(1, ChronoUnit.DAYS);

        // Ayer no, ni con paciente ni como franja libre.
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, ayer.plus(10, ChronoUnit.HOURS).toString(), 30)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_en_el_pasado"));

        // Hoy a primera hora (06:00; la madrugada no se agenda) si, aunque esa hora ya haya pasado: lo que no se registro a tiempo.
        long id = idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, hoyALas0.plus(6, ChronoUnit.HOURS).toString(), 30)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());

        // Reprogramarla a ayer tampoco.
        mockMvc.perform(put("/api/citas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idEspecialista
                                + ", \"fechaHoraInicio\": \"" + ayer.plus(9, ChronoUnit.HOURS) + "\", \"duracionMinutos\": 30, \"motivoCambio\": \"Se adelanta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cita_en_el_pasado"));
    }

    @Test
    void elAdministradorPuedeRegularizarUnaCitaDeUnDiaPasado() throws Exception {
        Instant ayer = LocalDate.now(ZoneId.of("America/Lima"))
                .atStartOfDay(ZoneId.of("America/Lima"))
                .toInstant()
                .minus(1, ChronoUnit.DAYS)
                .plus(10, ChronoUnit.HOURS);

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, ayer.toString(), 30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    // --- Utilidades ---

    private String cuerpoModificacion(String fechaHoraInicio, int duracionMinutos, String motivoCambio) {
        return "{\"idEspecialista\": " + idEspecialista
                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                + ", \"duracionMinutos\": " + duracionMinutos
                + ", \"motivoCambio\": \"" + motivoCambio + "\"}";
    }

    private String cuerpoCorrer(String desde, int minutos, String motivo) {
        return "{\"idSede\": " + idAmerica
                + ", \"idEspecialista\": " + idEspecialista
                + ", \"desde\": \"" + desde + "\""
                + ", \"minutos\": " + minutos
                + ", \"motivo\": \"" + motivo + "\"}";
    }

    private static String cuerpoCreacion(
            Long idSede, Long idEspecialista, Long idPaciente, String fechaHoraInicio, int duracionMinutos) {
        return "{\"idSede\": " + idSede
                + ", \"idEspecialista\": " + idEspecialista
                + (idPaciente == null ? "" : ", \"idPaciente\": " + idPaciente)
                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                + ", \"duracionMinutos\": " + duracionMinutos + "}";
    }

    /** Igual que {@link #idDeLaCitaCreada}, pero con sede y fecha elegidas: para el resumen del dia. */
    private long idDeLaCitaEnFecha(
            String autorizacion, Long idSede, Long idPacienteAsignado, String fechaHoraInicio) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idSede, idEspecialista, idPacienteAsignado, fechaHoraInicio, 30)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    /** Las 15:00 de Lima dentro de `dias` dias: lejos de la madrugada, que no se agenda. */
    private static Instant aLasTresDeLaTarde(int dias) {
        ZoneId lima = ZoneId.of("America/Lima");
        return LocalDate.now(lima).plusDays(dias).atTime(15, 0).atZone(lima).toInstant();
    }

    private static long idDe(String cuerpo) {
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private long idDeLaCitaCreada(String autorizacion, Long idPacienteAsignado) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(
                                idAmerica, idEspecialista, idPacienteAsignado, "2031-02-02T14:00:00Z", 30)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    /** Cita con paciente que empezo en {@code inicio}; la crea el Administrador, que puede regularizar (RB-35). */
    private long idDeLaCitaEnCurso(String autorizacion, Instant inicio, int duracionMinutos) throws Exception {
        // De 00:00 a 06:00 de Lima no se agenda (2026-12-15): una cita en curso
        // a la hora real no puede existir y la prueba no aplica (CI de noche).
        int horaDeLima = inicio.atZone(ZoneId.of("America/Lima")).getHour();
        int horaDeFin = inicio.plus(duracionMinutos, ChronoUnit.MINUTES).atZone(ZoneId.of("America/Lima")).getHour();
        Assumptions.assumeTrue(horaDeLima >= 6 && horaDeFin >= 6, "De madrugada no hay citas en curso.");
        String cuerpo = mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCreacion(idAmerica, idEspecialista, idPaciente, inicio.toString(), duracionMinutos)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return idDe(cuerpo);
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
