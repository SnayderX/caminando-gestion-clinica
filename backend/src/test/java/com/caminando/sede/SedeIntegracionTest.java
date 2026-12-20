package com.caminando.sede;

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
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Rol;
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
 * API de sedes de extremo a extremo (RF-02, CU-03; ADR-111): alta, detalle,
 * edicion sin cambiar el codigo, codigo duplicado, activar/desactivar, la
 * regla de que una sede inactiva no recibe citas ni pacientes nuevos, el
 * alcance por rol y la auditoria.
 *
 * <p>Usa las sedes y los roles reales sembrados por {@code
 * V2__datos_iniciales.sql} y {@code V3__sedes_iniciales.sql}. La clase es
 * transaccional: lo que crea se deshace al terminar cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class SedeIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.sedes";
    private static final String RECEPCION = "recepcion.sedes";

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
    private RegistroAuditoriaRepository auditoria;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idEspecialista;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedePorCodigo("AM");
        idAmerica = america.getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(rolPorNombre(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(rolPorNombre(RolSistema.RECEPCION));
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario cuentaEspecialista = new Usuario("especialista.sedes", passwordEncoder.encode(CONTRASENA), true);
        cuentaEspecialista.getRoles().add(rolPorNombre(RolSistema.ESPECIALISTA));
        usuarios.save(cuentaEspecialista);
        Especialista especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialistas.save(especialista);
        idEspecialista = especialista.getId();
    }

    // --- Listado (ADR-071) ---

    @Test
    void cualquierUsuarioListaLasSedesConSuEstado() throws Exception {
        mockMvc.perform(get("/api/sedes").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo == 'AM')].nombre").value("América"))
                .andExpect(jsonPath("$[?(@.codigo == 'AM')].activa").value(true));
    }

    // --- Alta (CU-03) ---

    @Test
    void elAdministradorCreaUnaSedeConContactoYNaceActiva() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"tr\", \"nombre\": \"Trujillo Centro\""
                                + ", \"direccion\": \"Jr. Pizarro 500\", \"telefono\": \"044 200 300\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.codigo").value("TR"))
                .andExpect(jsonPath("$.nombre").value("Trujillo Centro"))
                .andExpect(jsonPath("$.direccion").value("Jr. Pizarro 500"))
                .andExpect(jsonPath("$.telefono").value("044 200 300"))
                .andExpect(jsonPath("$.activa").value(true));

        assertThat(sedes.findByCodigo("TR")).isPresent();
        assertThat(auditoria.findAll())
                .extracting(RegistroAuditoria::getAccion)
                .contains("SEDE_CREADA");
    }

    @Test
    void elAltaSoloExigeCodigoYNombre() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"CH\", \"nombre\": \"Chimbote\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.direccion").doesNotExist())
                .andExpect(jsonPath("$.telefono").doesNotExist());
    }

    @Test
    void elAltaRechazaUnCodigoConEspacios() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"A M\", \"nombre\": \"Con espacio\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("codigo: solo admite letras mayúsculas y números"));
    }

    @Test
    void elAltaRechazaUnCodigoRepetido() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"am\", \"nombre\": \"América otra vez\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("sede_codigo_duplicado"));
    }

    @Test
    void recepcionNoGestionaSedes() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"XX\", \"nombre\": \"No debe existir\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));

        mockMvc.perform(get("/api/sedes/" + idAmerica).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden());

        assertThat(sedes.findByCodigo("XX")).isEmpty();
    }

    // --- Detalle y edicion ---

    @Test
    void elDetalleTraeLosDatosDeContacto() throws Exception {
        mockMvc.perform(get("/api/sedes/" + idAmerica).header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("AM"))
                .andExpect(jsonPath("$.nombre").value("América"))
                .andExpect(jsonPath("$.activa").value(true));
    }

    @Test
    void consultarUnaSedeInexistenteEs404() throws Exception {
        mockMvc.perform(get("/api/sedes/999999").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("sede_no_encontrada"));
    }

    @Test
    void laEdicionCambiaNombreYContactoPeroNuncaElCodigo() throws Exception {
        mockMvc.perform(put("/api/sedes/" + idAmerica)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"ZZ\", \"nombre\": \"América Norte\""
                                + ", \"direccion\": \"Av. América Norte 1200\", \"telefono\": \"044 100 100\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("AM"))
                .andExpect(jsonPath("$.nombre").value("América Norte"))
                .andExpect(jsonPath("$.direccion").value("Av. América Norte 1200"))
                .andExpect(jsonPath("$.telefono").value("044 100 100"));

        Sede america = sedes.findById(idAmerica).orElseThrow();
        assertThat(america.getCodigo()).isEqualTo("AM");
        assertThat(america.getDireccion()).isEqualTo("Av. América Norte 1200");
        assertThat(auditoria.findAll())
                .extracting(RegistroAuditoria::getAccion)
                .contains("SEDE_EDITADA");
    }

    @Test
    void laEdicionExigeElNombre() throws Exception {
        mockMvc.perform(put("/api/sedes/" + idAmerica)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("nombre: es obligatorio"));
    }

    // --- Activar y desactivar (sin eliminacion) ---

    @Test
    void desactivarYActivarCambianElEstadoYQuedanAuditados() throws Exception {
        mockMvc.perform(put("/api/sedes/" + idAmerica + "/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(false));

        // Sigue en el listado: lo que ya tiene se consulta igual.
        mockMvc.perform(get("/api/sedes").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo == 'AM')].activa").value(false));

        mockMvc.perform(put("/api/sedes/" + idAmerica + "/activar")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(true));

        assertThat(auditoria.findAll())
                .extracting(RegistroAuditoria::getAccion)
                .contains("SEDE_DESACTIVADA", "SEDE_ACTIVADA");
    }

    @Test
    void unaSedeInactivaNoRecibeCitasNuevas() throws Exception {
        desactivarAmerica();

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idEspecialista
                                + ", \"fechaHoraInicio\": \"2031-02-02T14:00:00Z\", \"duracionMinutos\": 30}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("sede_inactiva"));
    }

    @Test
    void unaSedeInactivaNoRegistraPacientesNuevos() throws Exception {
        desactivarAmerica();

        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Ana\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("sede_inactiva"));
    }

    // --- Utilidades ---

    private void desactivarAmerica() throws Exception {
        mockMvc.perform(put("/api/sedes/" + idAmerica + "/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk());
    }

    private Sede sedePorCodigo(String codigo) {
        return sedes.findByCodigo(codigo).orElseThrow(
                () -> new IllegalStateException("Falta la sede " + codigo + " sembrada por V3."));
    }

    private Rol rolPorNombre(RolSistema rol) {
        return roles.findByNombre(rol.nombre()).orElseThrow(
                () -> new IllegalStateException("Falta el rol " + rol.nombre() + " sembrado por V2."));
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
