package com.caminando.historiaclinica;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historia clinica de extremo a extremo: se abre con el alta del paciente y se
 * consulta desde su detalle (RF-11, ADR-038).
 *
 * <p>Usa las sedes reales sembradas por {@code V3__sedes_iniciales.sql}
 * (ADR-070). La clase es transaccional, de modo que los correlativos que
 * consume se deshacen al terminar cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class HistoriaClinicaIntegracionTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION_AMERICA = "recepcion.america.historia";
    private static final String RECEPCION_SIN_SEDES = "recepcion.sin.sede.historia";
    private static final String ADMINISTRADOR = "administrador.historia";
    private static final String ESPECIALISTA_A = "especialista.a.historia";
    private static final String ESPECIALISTA_B = "especialista.b.historia";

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
    private Long idEspecialistaA;
    private Long idEspecialistaB;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        idAmerica = america.getId();

        Usuario recepcion = new Usuario(RECEPCION_AMERICA, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        // Recepcion sin ninguna sede asignada: sirve para comprobar que la historia
        // solo se ve desde una sede del grupo del paciente (ADR-127). Caja no
        // entra a la historia clinica (RF-21, ADR-117), asi que no sirve para esto.
        Usuario recepcionSinSedes = new Usuario(RECEPCION_SIN_SEDES, passwordEncoder.encode(CONTRASENA), true);
        recepcionSinSedes.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        usuarios.save(recepcionSinSedes);

        // Para regularizar citas de dias pasados (RB-35): Recepcion no puede.
        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        idEspecialistaA = idDelEspecialistaCreado(ESPECIALISTA_A, america);
        idEspecialistaB = idDelEspecialistaCreado(ESPECIALISTA_B, america);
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
    void elAltaDelPacienteAbreSuHistoriaClinica() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.paciente.id").value(idPaciente))
                .andExpect(jsonPath("$.paciente.sedeRegistro.codigo").value("AM"))
                .andExpect(jsonPath("$.abiertaEn").isNotEmpty());
    }

    @Test
    void cadaPacienteTieneSuPropiaHistoria() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long primero = idDelPacienteCreado(autorizacion);
        long segundo = idDelPacienteCreado(autorizacion);

        assertThat(idDeLaHistoria(autorizacion, primero))
                .isNotEqualTo(idDeLaHistoria(autorizacion, segundo));
    }

    /**
     * La historia se ve como el paciente: solo desde una sede de su grupo
     * (ADR-127, deroga lo transversal de ADR-077). Sin sedes no ve ninguna,
     * y para el no existe.
     */
    @Test
    void unUsuarioSinSedesNoVeLaHistoriaYParaElNoExiste() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION_AMERICA));

        mockMvc.perform(get(ruta(idPaciente))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_SIN_SEDES)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    @Test
    void devuelveNoEncontradoCuandoElPacienteNoExiste() throws Exception {
        mockMvc.perform(get(ruta(9_999_999L))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    @Test
    void exigeAutenticacion() throws Exception {
        mockMvc.perform(get(ruta(1L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"));
    }

    // --- Podologo de la ultima cita y atenciones (RB-18, ADR-033) ---

    @Test
    void unPacienteSinNingunaCitaNoTienePodologoNiAtenciones() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podologoUltimaCita").doesNotExist())
                .andExpect(jsonPath("$.atenciones").isArray())
                .andExpect(jsonPath("$.atenciones").isEmpty());
    }

    @Test
    void unaCitaPendienteSinAtencionDaPodologoPeroNingunaAtencion() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);
        idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaA, "2031-03-01T21:00:00Z");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podologoUltimaCita.id").value(idEspecialistaA))
                .andExpect(jsonPath("$.atenciones").isEmpty());
    }

    @Test
    void elPodologoEsElDeLaCitaMasRecienteYLasAtencionesQuedanEnOrdenDescendente() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        long citaAntigua = idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaA, "2031-03-01T21:00:00Z");
        registrarAtencion(citaAntigua, ESPECIALISTA_A, "Primera atencion.");
        long citaReciente = idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaB, "2031-03-15T21:00:00Z");
        registrarAtencion(citaReciente, ESPECIALISTA_B, "Segunda atencion.");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podologoUltimaCita.id").value(idEspecialistaB))
                .andExpect(jsonPath("$.atenciones.length()").value(2))
                .andExpect(jsonPath("$.atenciones[0].observacion").value("Segunda atencion."))
                .andExpect(jsonPath("$.atenciones[0].especialista.id").value(idEspecialistaB))
                .andExpect(jsonPath("$.atenciones[1].observacion").value("Primera atencion."))
                .andExpect(jsonPath("$.atenciones[1].especialista.id").value(idEspecialistaA));
    }

    @Test
    void unaCitaCanceladaMasRecienteDeterminaElPodologoPeroNoApareceEnAtenciones() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        long citaAtendida = idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaA, "2031-03-01T21:00:00Z");
        registrarAtencion(citaAtendida, ESPECIALISTA_A, "Unica atencion.");
        long citaCancelada = idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaB, "2031-03-20T21:00:00Z");
        mockMvc.perform(put("/api/citas/" + citaCancelada + "/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk());

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podologoUltimaCita.id").value(idEspecialistaB))
                .andExpect(jsonPath("$.atenciones.length()").value(1))
                .andExpect(jsonPath("$.atenciones[0].observacion").value("Unica atencion."));
    }

    @Test
    void laFichaMuestraLaCitaCompletaMasRecienteNoSoloElPodologo() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);
        long idCita = idDeLaCitaCreadaConMotivo(
                autorizacion, idPaciente, idEspecialistaA, "2031-03-01T21:00:00Z", "Control post-quirúrgico");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ultimaCita.id").value(idCita))
                .andExpect(jsonPath("$.ultimaCita.sede.codigo").value("AM"))
                .andExpect(jsonPath("$.ultimaCita.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.ultimaCita.motivo").value("Control post-quirúrgico"));
    }

    @Test
    void laAtencionLlevaElMotivoDeSuCita() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);
        long idCita = idDeLaCitaCreadaConMotivo(
                autorizacion, idPaciente, idEspecialistaA, "2031-03-01T21:00:00Z", "Control post-quirúrgico");
        registrarAtencion(idCita, ESPECIALISTA_A, "Sin novedad.");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atenciones[0].motivo").value("Control post-quirúrgico"));
    }

    // --- Sedes donde se atendio e inasistencias recientes (RB-23) ---

    @Test
    void unPacienteSinCitasNoTieneSedesNiInasistencias() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sedesDondeSeAtendio").isEmpty())
                .andExpect(jsonPath("$.inasistenciasRecientes").value(0))
                .andExpect(jsonPath("$.mesesInasistencias").value(6))
                // Umbral sembrado por V25 (ADR-112), para el aviso en la ficha y en nueva cita (reunion del 2026-09-04).
                .andExpect(jsonPath("$.umbralInasistencias").value(3))
                .andExpect(jsonPath("$.inasistenciasRecurrentes").value(false));
    }

    @Test
    void soloLasCitasAtendidasCuentanComoSedeDondeSeAtendio() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        long citaAtendida = idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaA, "2031-03-01T21:00:00Z");
        registrarAtencion(citaAtendida, ESPECIALISTA_A, "Sin novedad.");
        // Pendiente, sin atender: no debe aparecer como "sede donde se atendio".
        idDeLaCitaCreada(autorizacion, idPaciente, idEspecialistaA, "2031-03-15T21:00:00Z");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sedesDondeSeAtendio.length()").value(1))
                .andExpect(jsonPath("$.sedesDondeSeAtendio[0].codigo").value("AM"));
    }

    @Test
    void cuentaLasInasistenciasRecientesDelPaciente() throws Exception {
        String autorizacion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = idDelPacienteCreado(autorizacion);

        // Relativas a ahora: la ventana de "recientes" tambien lo es (ver
        // ServicioAvisos.desdeInasistenciasRecientes), una fecha fija se
        // saldria de rango con el tiempo. Son dias pasados: las regulariza el
        // Administrador (RB-35).
        String administrador = autorizacion(ADMINISTRADOR);
        long primera = idDeLaCitaCreada(
                administrador, idPaciente, idEspecialistaA, LocalDate.now(LIMA).minusDays(10).atTime(15, 0).atZone(LIMA).toInstant().toString());
        mockMvc.perform(put("/api/citas/" + primera + "/no-asistio")
                .header(HttpHeaders.AUTHORIZATION, autorizacion));
        long segunda = idDeLaCitaCreada(
                administrador, idPaciente, idEspecialistaA, LocalDate.now(LIMA).minusDays(20).atTime(15, 0).atZone(LIMA).toInstant().toString());
        mockMvc.perform(put("/api/citas/" + segunda + "/no-asistio")
                .header(HttpHeaders.AUTHORIZATION, autorizacion));

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inasistenciasRecientes").value(2));
    }

    private long idDeLaCitaCreadaConMotivo(
            String autorizacion, long idPaciente, long idEspecialista, String fechaHoraInicio, String motivo)
            throws Exception {
        String cuerpo = mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica
                                + ", \"idEspecialista\": " + idEspecialista
                                + ", \"idPaciente\": " + idPaciente
                                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                                + ", \"duracionMinutos\": 30"
                                + ", \"motivo\": \"" + motivo + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(primerId(cuerpo));
    }

    private long idDeLaCitaCreada(String autorizacion, long idPaciente, long idEspecialista, String fechaHoraInicio)
            throws Exception {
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
        return Long.parseLong(primerId(cuerpo));
    }

    private void registrarAtencion(long idCita, String identificadorEspecialista, String observacion) throws Exception {
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(identificadorEspecialista))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"" + observacion + "\"}"))
                .andExpect(status().isOk());
    }

    private static String ruta(long idPaciente) {
        return "/api/pacientes/" + idPaciente + "/historia-clinica";
    }

    private String idDeLaHistoria(String autorizacion, long idPaciente) throws Exception {
        String cuerpo = mockMvc.perform(
                        get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return primerId(cuerpo);
    }

    private long idDelPacienteCreado(String autorizacion) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(primerId(cuerpo));
    }

    /**
     * El identificador del recurso es el primer campo de la respuesta; el
     * paciente y la sede traen otros "id" mas adelante, de ahi el anclaje al
     * principio del cuerpo.
     */
    private static String primerId(String cuerpo) {
        return cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1");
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
