package com.caminando.fisioterapia;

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
 * Fisioterapia de Fase 2 (ADR-097, ADR-100; RF-25, CU-19): evaluacion inicial
 * propia, plan de tratamiento con un solo activo por paciente, sesiones que
 * nacen de la atencion de una cita de Fisioterapia y completan el plan al
 * alcanzar las previstas.
 *
 * <p>Los pacientes se crean por la API para que nazcan con su historia
 * clinica (ADR-076). Hay un podologo para comprobar que la especialidad, y no
 * solo el rol, es lo que da acceso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class FisioterapiaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.fisio";
    private static final String FISIOTERAPEUTA = "fisio.fisio";
    private static final String PODOLOGO = "podologo.fisio";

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
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idFisioterapeuta;
    private Long idPodologo;
    private Long idPaciente;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        idFisioterapeuta = especialista(FISIOTERAPEUTA, "Fabiola", america, especialidad("Terapia general")).getId();
        idPodologo = especialista(PODOLOGO, "Luis", america, especialidad("Podología")).getId();

        idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));
    }

    @Test
    void laEvaluacionLaGuardaSoloElFisioterapeutaYSeReemplaza() throws Exception {
        String fisio = autorizacion(FISIOTERAPEUTA);
        String cuerpo = "{\"fecha\": \"2026-03-01\", \"motivo\": \"Dolor lumbar\", \"zonaAfectada\": \"Lumbar\","
                + " \"dolor\": 7, \"fuerzaMuscular\": \"4/5\", \"objetivo\": \"Reducir dolor\", \"sesionesPrevistas\": 8}";

        String primera = mockMvc.perform(put(rutaEvaluacion())
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialista.nombre").value("Fabiola"))
                .andExpect(jsonPath("$.dolor").value(7))
                .andExpect(jsonPath("$.sesionesPrevistas").value(8))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long idFicha = idDe(primera);

        // La historia la trae junto a la podologica.
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluacionFisioterapeutica.id").value(idFicha))
                .andExpect(jsonPath("$.evaluacionFisioterapeutica.zonaAfectada").value("Lumbar"))
                .andExpect(jsonPath("$.evaluacionPodologica").doesNotExist());

        // Guardar de nuevo reemplaza la misma ficha: no hay versiones.
        mockMvc.perform(put(rutaEvaluacion())
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"2026-03-02\", \"dolor\": 4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idFicha))
                .andExpect(jsonPath("$.dolor").value(4))
                .andExpect(jsonPath("$.zonaAfectada").doesNotExist());

        // Un podologo tiene el rol, pero no la especialidad; Recepcion, ni el rol.
        mockMvc.perform(put(rutaEvaluacion())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(put(rutaEvaluacion())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden());
    }

    @Test
    void abreEditaYCierraUnPlanYSoloHayUnoActivo() throws Exception {
        String fisio = autorizacion(FISIOTERAPEUTA);
        String recepcion = autorizacion(RECEPCION);

        long idPlan = idDe(mockMvc.perform(post(rutaPlanes())
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetivo\": \"Recuperar movilidad\", \"sesionesPrevistas\": 6, \"fechaInicio\": \"2026-03-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.sesionesRealizadas").value(0))
                .andExpect(jsonPath("$.especialista.nombre").value("Fabiola"))
                .andExpect(jsonPath("$.cerradoEn").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString());

        // Solo un plan activo a la vez.
        mockMvc.perform(post(rutaPlanes())
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 3, \"fechaInicio\": \"2026-03-05\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("plan_tratamiento_activo_existente"));

        // El podologo no lo abre; Recepcion tampoco.
        mockMvc.perform(post(rutaPlanes())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 3, \"fechaInicio\": \"2026-03-05\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(rutaPlanes())
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 3, \"fechaInicio\": \"2026-03-05\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put(rutaPlanes() + "/" + idPlan)
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetivo\": \"Recuperar movilidad completa\", \"sesionesPrevistas\": 8, \"fechaInicio\": \"2026-03-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objetivo").value("Recuperar movilidad completa"))
                .andExpect(jsonPath("$.sesionesPrevistas").value(8));

        // Todos lo consultan; solo el fisioterapeuta lo gestiona.
        mockMvc.perform(get(rutaPlanes()).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planes.length()").value(1))
                .andExpect(jsonPath("$.planes[0].id").value(idPlan))
                .andExpect(jsonPath("$.puedeGestionar").value(false));
        mockMvc.perform(get(rutaPlanes()).header(HttpHeaders.AUTHORIZATION, fisio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puedeGestionar").value(true));

        // Abandonar exige motivo.
        mockMvc.perform(put(rutaPlanes() + "/" + idPlan + "/cerrar")
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ABANDONADO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cierre_plan_invalido"));
        mockMvc.perform(put(rutaPlanes() + "/" + idPlan + "/cerrar")
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"ABANDONADO\", \"motivo\": \"El paciente dejó de venir\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ABANDONADO"))
                .andExpect(jsonPath("$.motivoCierre").value("El paciente dejó de venir"))
                .andExpect(jsonPath("$.cerradoPor").value("Fabiola"))
                .andExpect(jsonPath("$.cerradoEn").isNotEmpty());

        // Un plan cerrado no se toca ni se reabre; pero ya se puede abrir otro.
        mockMvc.perform(put(rutaPlanes() + "/" + idPlan + "/cerrar")
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"COMPLETADO\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_plan_invalido"));
        mockMvc.perform(put(rutaPlanes() + "/" + idPlan)
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 9, \"fechaInicio\": \"2026-03-01\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post(rutaPlanes())
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 3, \"fechaInicio\": \"2026-04-01\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get(rutaPlanes()).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.planes.length()").value(2))
                .andExpect(jsonPath("$.planes[0].estado").value("ACTIVO"))
                .andExpect(jsonPath("$.planes[1].estado").value("ABANDONADO"));
    }

    @Test
    void lasAtencionesDeFisioterapiaSonSesionesYCompletanElPlan() throws Exception {
        String fisio = autorizacion(FISIOTERAPEUTA);
        String recepcion = autorizacion(RECEPCION);
        long idPlan = idDelPlanAbierto(fisio, 2);

        long primeraCita = idDeLaCitaCreada(recepcion, idFisioterapeuta, "2031-03-02T14:00:00Z");
        mockMvc.perform(post(rutaAtencion(primeraCita))
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dolorInicio\": 7, \"vincularAlPlan\": true, \"evolucion\": \"Tolera bien\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesion.idPlan").value(idPlan))
                .andExpect(jsonPath("$.sesion.numero").value(1))
                .andExpect(jsonPath("$.sesion.sesionesPrevistas").value(2))
                .andExpect(jsonPath("$.sesion.evolucion").value("Tolera bien"));

        mockMvc.perform(get(rutaPlanes()).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.planes[0].estado").value("ACTIVO"))
                .andExpect(jsonPath("$.planes[0].sesionesRealizadas").value(1))
                .andExpect(jsonPath("$.planes[0].sesiones[0].numero").value(1))
                .andExpect(jsonPath("$.planes[0].sesiones[0].dolor").value(7))
                .andExpect(jsonPath("$.planes[0].sesiones[0].idCita").value(primeraCita))
                .andExpect(jsonPath("$.planes[0].sesiones[0].especialista.nombre").value("Fabiola"));

        // Recepcion registra la segunda en nombre del fisioterapeuta (ADR-094):
        // es la ultima prevista y el plan queda completado en el acto.
        long segundaCita = idDeLaCitaCreada(recepcion, idFisioterapeuta, "2031-03-09T14:00:00Z");
        mockMvc.perform(post(rutaAtencion(segundaCita))
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dolorInicio\": 3, \"vincularAlPlan\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesion.numero").value(2));
        mockMvc.perform(get(rutaPlanes()).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.planes[0].estado").value("COMPLETADO"))
                .andExpect(jsonPath("$.planes[0].sesionesRealizadas").value(2))
                .andExpect(jsonPath("$.planes[0].cerradoPor").value("Rocío"))
                .andExpect(jsonPath("$.planes[0].sesiones[1].dolor").value(3));

        // La historia muestra a que sesion pertenece cada atencion.
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.atenciones[0].sesion.numero").value(2))
                .andExpect(jsonPath("$.atenciones[1].sesion.numero").value(1));

        // Corregir la atencion edita la evolucion y no desvincula la sesion.
        mockMvc.perform(put(rutaAtencion(primeraCita))
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dolorInicio\": 7, \"vincularAlPlan\": false, \"evolucion\": \"Corregida\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesion.numero").value(1))
                .andExpect(jsonPath("$.sesion.evolucion").value("Corregida"));

        // Sin plan activo ya no hay a que vincular.
        long terceraCita = idDeLaCitaCreada(recepcion, idFisioterapeuta, "2031-03-16T14:00:00Z");
        mockMvc.perform(post(rutaAtencion(terceraCita))
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vincularAlPlan\": true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("sesion_no_aplicable"));
        // Sin pedirlo, la atencion se registra normal, sin sesion. Otra cita:
        // la anterior ya quedo Atendida en la transaccion compartida de la prueba.
        long cuartaCita = idDeLaCitaCreada(recepcion, idFisioterapeuta, "2031-03-23T14:00:00Z");
        mockMvc.perform(post(rutaAtencion(cuartaCita))
                        .header(HttpHeaders.AUTHORIZATION, fisio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\": \"Control\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesion").doesNotExist());
    }

    @Test
    void unaAtencionDePodologiaNoPuedeSerSesionDelPlan() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        idDelPlanAbierto(autorizacion(FISIOTERAPEUTA), 4);
        long idCita = idDeLaCitaCreada(recepcion, idPodologo, "2031-03-02T14:00:00Z");

        mockMvc.perform(post(rutaAtencion(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vincularAlPlan\": true, \"evolucion\": \"No corresponde\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("sesion_no_aplicable"));

        // Las sesiones previstas no pueden bajar de las registradas.
        long idPlan = idDe(mockMvc.perform(get(rutaPlanes()).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceFirst("^\\{\"planes\"\\s*:\\s*\\[", ""));
        for (String inicio : new String[] {"2031-03-03T14:00:00Z", "2031-03-04T14:00:00Z"}) {
            mockMvc.perform(post(rutaAtencion(idDeLaCitaCreada(recepcion, idFisioterapeuta, inicio)))
                            .header(HttpHeaders.AUTHORIZATION, recepcion)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"vincularAlPlan\": true}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(put(rutaPlanes() + "/" + idPlan)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(FISIOTERAPEUTA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 1, \"fechaInicio\": \"2026-03-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("sesiones_previstas_invalidas"));
        mockMvc.perform(put(rutaPlanes() + "/" + idPlan)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(FISIOTERAPEUTA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesionesPrevistas\": 2, \"fechaInicio\": \"2026-03-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesionesPrevistas").value(2))
                // Bajar las previstas hasta las realizadas no completa el plan solo: eso lo decide el especialista.
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    // --- Utilidades ---

    private String rutaEvaluacion() {
        return "/api/pacientes/" + idPaciente + "/historia-clinica/evaluacion-fisioterapeutica";
    }

    private String rutaPlanes() {
        return "/api/pacientes/" + idPaciente + "/planes-tratamiento";
    }

    private static String rutaAtencion(long idCita) {
        return "/api/citas/" + idCita + "/atencion";
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    private Especialista especialista(String identificador, String nombres, Sede sede, Especialidad especialidad) {
        Usuario cuenta = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres(nombres);
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista especialista = new Especialista(cuenta);
        especialista.getSedes().add(sede);
        especialista.getEspecialidades().add(especialidad);
        return especialistas.save(especialista);
    }

    private static long idDe(String cuerpo) {
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private long idDelPlanAbierto(String autorizacion, int sesionesPrevistas) throws Exception {
        return idDe(mockMvc.perform(post(rutaPlanes())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetivo\": \"Objetivo\", \"sesionesPrevistas\": " + sesionesPrevistas
                                + ", \"fechaInicio\": \"2026-03-01\"}"))
                .andExpect(status().isCreated())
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

    private long idDeLaCitaCreada(String autorizacion, Long idEspecialista, String fechaHoraInicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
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
