package com.caminando.atencion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * La atencion de Fase 2 (ADR-097, ADR-099): procedimientos de la especialidad
 * del especialista (RB-27), diagnostico, dolor, proxima cita, quien la
 * registro, correccion solo por el especialista de la cita o quien la
 * registro (RB-32), y fotos vinculadas.
 *
 * <p>Los pacientes se crean por la API para que nazcan con su historia
 * clinica (ADR-076); los procedimientos, por repositorio, porque aqui no se
 * prueba su gestion.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class AtencionEnriquecidaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.atencion2";
    private static final String OTRA_RECEPCION = "otra.recepcion.atencion2";
    private static final String PODOLOGO = "podologo.atencion2";
    private static final String OTRO_PODOLOGO = "otro.podologo.atencion2";
    private static final String TERAPEUTA = "terapeuta.atencion2";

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
    private Long idOtroPodologo;
    private Long idTerapeuta;
    private Long idPaciente;
    private Long idQuiropodia;
    private Long idInactivo;
    private Long idDeFisioterapia;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();
        Especialidad podologia = especialidad("Podología");
        Especialidad fisioterapia = especialidad("Terapia general");

        for (String identificador : new String[] {RECEPCION, OTRA_RECEPCION}) {
            Usuario recepcion = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
            recepcion.setNombres("Rocío");
            recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
            recepcion.getSedes().add(america);
            usuarios.save(recepcion);
        }

        idPodologo = especialista(PODOLOGO, america, podologia).getId();
        idOtroPodologo = especialista(OTRO_PODOLOGO, america, podologia).getId();
        idTerapeuta = especialista(TERAPEUTA, america, fisioterapia).getId();

        idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));

        Procedimiento quiropodia = new Procedimiento("Quiropodia", podologia);
        procedimientos.save(quiropodia);
        idQuiropodia = quiropodia.getId();
        Procedimiento inactivo = new Procedimiento("Antiguo", podologia);
        inactivo.setActivo(false);
        procedimientos.save(inactivo);
        idInactivo = inactivo.getId();
        Procedimiento deFisioterapia = new Procedimiento("Electroterapia", fisioterapia);
        procedimientos.save(deFisioterapia);
        idDeFisioterapia = deFisioterapia.getId();
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    private Especialista especialista(String identificador, Sede sede, Especialidad especialidad) {
        Usuario cuenta = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista especialista = new Especialista(cuenta);
        especialista.getSedes().add(sede);
        especialista.getEspecialidades().add(especialidad);
        return especialistas.save(especialista);
    }

    @Test
    void registraProcedimientosDiagnosticoDolorYProximaCita() throws Exception {
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION));

        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Sin novedad.\", \"diagnostico\": \"Onicocriptosis\","
                                + " \"indicaciones\": \"Calzado ancho\", \"dolorInicio\": 6, \"proximaCitaDias\": 15,"
                                + " \"idsProcedimientos\": [" + idQuiropodia + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostico").value("Onicocriptosis"))
                .andExpect(jsonPath("$.dolorInicio").value(6))
                .andExpect(jsonPath("$.proximaCitaDias").value(15))
                .andExpect(jsonPath("$.procedimientos[0].nombre").value("Quiropodia"))
                .andExpect(jsonPath("$.fotos").isEmpty())
                .andExpect(jsonPath("$.registradaPor").value("Luis"))
                .andExpect(jsonPath("$.modificadaEn").doesNotExist())
                .andExpect(jsonPath("$.editablePorUsuarioActual").value(true));

        // La historia del paciente ya muestra lo registrado (RB-18).
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atenciones[0].procedimientos[0]").value("Quiropodia"))
                .andExpect(jsonPath("$.atenciones[0].diagnostico").value("Onicocriptosis"))
                .andExpect(jsonPath("$.atenciones[0].proximaCitaDias").value(15));
    }

    @Test
    void rechazaProcedimientosInactivosODeOtraEspecialidadYDolorFueraDeRango() throws Exception {
        String podologo = autorizacion(PODOLOGO);
        String recepcion = autorizacion(RECEPCION);

        mockMvc.perform(post(ruta(idDeLaCitaCreada(recepcion, "2031-02-02T14:00:00Z")))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idInactivo + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("procedimiento_no_aplicable"));

        mockMvc.perform(post(ruta(idDeLaCitaCreada(recepcion, "2031-02-02T15:00:00Z")))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idDeFisioterapia + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("procedimiento_no_aplicable"));

        mockMvc.perform(post(ruta(idDeLaCitaCreada(recepcion, "2031-02-02T16:00:00Z")))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dolorInicio\": 11}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("dolorInicio: va de 0 a 10"));
    }

    @Test
    void laCorrigeElEspecialistaDeLaCitaOQuienLaRegistroYNadieMas() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion);
        // La registra Recepcion en nombre del especialista (ADR-094).
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Primera version\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registradaPor").value("Rocío"));

        // Quien la registro puede corregirla.
        mockMvc.perform(put(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Corregida\", \"idsProcedimientos\": [" + idQuiropodia + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.observacion").value("Corregida"))
                .andExpect(jsonPath("$.procedimientos.length()").value(1))
                .andExpect(jsonPath("$.modificadaPor").value("Rocío"))
                .andExpect(jsonPath("$.modificadaEn").isNotEmpty());

        // El especialista de la cita tambien.
        mockMvc.perform(put(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diagnostico\": \"Dx\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostico").value("Dx"))
                // Reemplaza el bloque entero: la observacion anterior se fue.
                .andExpect(jsonPath("$.observacion").doesNotExist());

        // Otra recepcionista y otro podologo, no.
        mockMvc.perform(put(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(OTRA_RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(get(ruta(idCita)).header(HttpHeaders.AUTHORIZATION, autorizacion(OTRO_PODOLOGO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.editablePorUsuarioActual").value(false));
        mockMvc.perform(put(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(OTRO_PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaFotoSubidaConLaAtencionApareceEnEllaYEnLaHistoria() throws Exception {
        String podologo = autorizacion(PODOLOGO);
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION));
        long idAtencion = idDeLaAtencionRegistrada(idCita, podologo);

        mockMvc.perform(multipart("/api/pacientes/" + idPaciente + "/historia-clinica/documentos")
                        .file(new MockMultipartFile("archivo", "pie.png", "image/png", pngMinimo()))
                        .param("tipo", "FOTOGRAFIA")
                        .param("idAtencion", String.valueOf(idAtencion))
                        .header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idAtencion").value(idAtencion));

        mockMvc.perform(get(ruta(idCita)).header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotos[0].nombreArchivo").value("pie.png"));
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica/documentos")
                        .header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idAtencion").value(idAtencion));
    }

    @Test
    void unaFotoNoPuedeColgarDeLaAtencionDeOtroPaciente() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idAtencion = idDeLaAtencionRegistrada(idDeLaCitaCreada(recepcion), recepcion);
        long idOtroPaciente = idDelPacienteCreado(recepcion);

        mockMvc.perform(multipart("/api/pacientes/" + idOtroPaciente + "/historia-clinica/documentos")
                        .file(new MockMultipartFile("archivo", "pie.png", "image/png", pngMinimo()))
                        .param("tipo", "FOTOGRAFIA")
                        .param("idAtencion", String.valueOf(idAtencion))
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("documento_invalido"));
    }

    /**
     * Al registrar la atencion se ofrecen primero los procedimientos que mas
     * registro el especialista de la cita (2026-12-16); de otro especialista
     * no se cuentan.
     */
    @Test
    void sugiereLosProcedimientosQueMasUsaElEspecialistaDeLaCita() throws Exception {
        Procedimiento unas = new Procedimiento("Corte de uñas", especialidad("Podología"));
        procedimientos.save(unas);
        String recepcion = autorizacion(RECEPCION);
        String podologo = autorizacion(PODOLOGO);
        String[][] atenciones = {
            {"2031-02-02T14:00:00Z", "[" + unas.getId() + "]"},
            {"2031-02-02T15:00:00Z", "[" + unas.getId() + ", " + idQuiropodia + "]"},
            {"2031-02-02T16:00:00Z", "[" + unas.getId() + "]"},
        };
        for (String[] una : atenciones) {
            mockMvc.perform(post(ruta(idDeLaCitaCreada(recepcion, una[0])))
                            .header(HttpHeaders.AUTHORIZATION, podologo)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"idsProcedimientos\": " + una[1] + "}"))
                    .andExpect(status().isOk());
        }
        long nueva = idDeLaCitaCreada(recepcion, "2031-02-03T14:00:00Z");

        mockMvc.perform(get(ruta(nueva) + "/procedimientos-sugeridos").header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.masUsados.length()").value(2))
                .andExpect(jsonPath("$.masUsados[0]").value(unas.getId()))
                .andExpect(jsonPath("$.masUsados[1]").value(idQuiropodia))
                .andExpect(jsonPath("$.delPaquete").isEmpty());
    }

    /**
     * Se registro la atencion con el especialista equivocado (2026-12-16):
     * Recepcion corrige quien la atendio, sin motivo, y queda en el historial
     * de la cita. El especialista no puede.
     */
    @Test
    void recepcionCorrigeQuienAtendioYQuedaEnElHistorial() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion);
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idQuiropodia + "]}"))
                .andExpect(status().isOk());

        mockMvc.perform(put(ruta(idCita) + "/especialista")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idOtroPodologo + "}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put(ruta(idCita) + "/especialista")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idOtroPodologo + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ATENDIDO"))
                .andExpect(jsonPath("$.especialista.id").value(idOtroPodologo));

        mockMvc.perform(get("/api/citas/" + idCita + "/historial").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivo").value("Corrección de quién la atendió."));
    }

    /**
     * Si lo registrado no es de la especialidad del nuevo especialista, no se
     * corrige: la historia quedaria con un procedimiento ajeno a quien lo hizo.
     */
    @Test
    void noSeCorrigeAUnEspecialistaDeOtraEspecialidadQueLaDeLosProcedimientos() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion);
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idQuiropodia + "]}"))
                .andExpect(status().isOk());

        mockMvc.perform(put(ruta(idCita) + "/especialista")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idTerapeuta + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("procedimiento_no_aplicable"));

        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.especialista.id").value(idPodologo));
    }

    /** Antes de atender se cambia con la modificacion de siempre, no con esta. */
    @Test
    void soloSeCorrigeUnaCitaYaAtendida() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion);
        mockMvc.perform(put(ruta(idCita) + "/especialista")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idOtroPodologo + "}"))
                .andExpect(status().isNotFound());
    }

    // --- Utilidades ---

    private static String ruta(long idCita) {
        return "/api/citas/" + idCita + "/atencion";
    }

    /** Cabecera PNG minima: basta para que el tipo se detecte como imagen. */
    private static byte[] pngMinimo() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
    }

    private static long idDe(String cuerpo) {
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private long idDeLaAtencionRegistrada(long idCita, String autorizacion) throws Exception {
        return idDe(mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private long idDelPacienteCreado(String autorizacion) throws Exception {
        return idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private long idDeLaCitaCreada(String autorizacion) throws Exception {
        return idDeLaCitaCreada(autorizacion, "2031-02-02T14:00:00Z");
    }

    private long idDeLaCitaCreada(String autorizacion, String fechaHoraInicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica
                                + ", \"idEspecialista\": " + idPodologo
                                + ", \"idPaciente\": " + idPaciente
                                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                                + ", \"duracionMinutos\": 30}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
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
