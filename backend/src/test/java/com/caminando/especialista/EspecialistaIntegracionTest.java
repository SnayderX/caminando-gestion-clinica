package com.caminando.especialista;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
 * API de especialistas de extremo a extremo (RF-04, CU-04; ADR-094): alta que
 * crea la cuenta, listado, edicion con sedes sincronizadas, activar y
 * desactivar, alcance por rol y catalogo de especialidades.
 *
 * <p>Usa las sedes, los roles y las especialidades reales sembrados por las
 * migraciones. La clase es transaccional, de modo que lo que crea se deshace
 * al terminar cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class EspecialistaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.especialistas";
    private static final String RECEPCION = "recepcion.especialistas";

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
    private EspecialidadRepository especialidades;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idKids;
    private Long idPodologia;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedePorCodigo("AM");
        idAmerica = america.getId();
        idKids = sedePorCodigo("KI").getId();
        idPodologia = especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals("Podología"))
                .map(Especialidad::getId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta la especialidad Podología sembrada por V9."));

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(rolPorNombre(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(rolPorNombre(RolSistema.RECEPCION));
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);
    }

    private Sede sedePorCodigo(String codigo) {
        return sedes.findByCodigo(codigo).orElseThrow(
                () -> new IllegalStateException("Falta la sede " + codigo + " sembrada por V3."));
    }

    private Rol rolPorNombre(RolSistema rol) {
        return roles.findByNombre(rol.nombre()).orElseThrow(
                () -> new IllegalStateException("Falta el rol " + rol.nombre() + " sembrado por V2."));
    }

    // --- Alta (CU-04): crea la cuenta y el perfil a la vez (ADR-090) ---

    @Test
    void elAdministradorDaDeAltaUnEspecialistaConSuCuenta() throws Exception {
        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("nueva.podologa", idAmerica, idPodologia)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.identificadorAcceso").value("nueva.podologa"))
                .andExpect(jsonPath("$.nombre").value("Ana Quispe"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.sedes.length()").value(1))
                .andExpect(jsonPath("$.sedes[0].codigo").value("AM"))
                .andExpect(jsonPath("$.especialidades[0].nombre").value("Podología"));

        // La cuenta nace con el rol Especialista y las mismas sedes que el perfil (ADR-094).
        Usuario cuenta = usuarios.findConAutorizacionByIdentificadorAcceso("nueva.podologa").orElseThrow();
        assertThat(cuenta.getRoles()).extracting(Rol::getNombre).containsExactly(RolSistema.ESPECIALISTA.nombre());
        assertThat(cuenta.getSedes()).extracting(Sede::getCodigo).containsExactly("AM");

        // Y puede iniciar sesion con la contrasena que fijo el Administrador.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificadorAcceso\": \"nueva.podologa\", \"contrasena\": \"" + CONTRASENA
                                + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void elAltaSinEspecialidadEsValida() throws Exception {
        // La asignacion de especialidades sigue pendiente con el cliente (ADR-060): el campo es opcional.
        String cuerpo = "{\"identificadorAcceso\": \"sin.especialidad\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"idsSedes\": [" + idAmerica + "]}";

        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especialidades").isEmpty());
    }

    @Test
    void elAltaSinNingunaSedeEsInvalida() throws Exception {
        String cuerpo = "{\"identificadorAcceso\": \"sin.sede\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"idsSedes\": []}";

        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("idsSedes: es obligatoria al menos una sede"));
    }

    @Test
    void elAltaRechazaUnIdentificadorYaRegistrado() throws Exception {
        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta(RECEPCION, idAmerica, idPodologia)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("identificador_acceso_duplicado"));
    }

    @Test
    void elAltaRechazaUnaEspecialidadInexistente() throws Exception {
        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("especialidad.invalida", idAmerica, 999999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("especialidad_no_encontrada"));
    }

    @Test
    void elAltaRechazaUnaSedeInexistente() throws Exception {
        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("sede.invalida", 999999L, idPodologia)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("sede_no_encontrada"));
    }

    // --- Alcance por rol (RB-17) ---

    @Test
    void unRolDistintoDeAdministradorNoPuedeDarDeAlta() throws Exception {
        mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("intento.recepcion", idAmerica, idPodologia)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    @Test
    void unRolDistintoDeAdministradorNoPuedeConsultarNiEditar() throws Exception {
        long id = idDelCreado(cuerpoAlta("solo.lectura", idAmerica, idPodologia));
        String recepcion = autorizacion(RECEPCION);

        mockMvc.perform(get("/api/especialistas/" + id).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/especialistas/" + id + "/desactivar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
    }

    @Test
    void elListadoSigueAbiertoALaRecepcionParaAgendar() throws Exception {
        // ADR-087 sigue vigente para el listado: la pantalla de citas lo necesita (RB-05).
        idDelCreado(cuerpoAlta("visible.recepcion", idAmerica, idPodologia));

        mockMvc.perform(get("/api/especialistas").param("idSede", String.valueOf(idAmerica))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Ana Quispe')].activo").value(true))
                .andExpect(jsonPath("$[?(@.nombre == 'Ana Quispe')].especialidades[0]").value("Podología"));
    }

    // --- Consulta y edicion ---

    @Test
    void consultarUnEspecialistaInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/especialistas/999999").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("especialista_no_encontrado"));
    }

    @Test
    void editarCambiaElNombreLasSedesYLasEspecialidadesEnLaCuentaYEnElPerfil() throws Exception {
        long id = idDelCreado(cuerpoAlta("editable", idAmerica, idPodologia));

        String cuerpo = "{\"nombres\": \"Rosa\", \"apellidos\": \"Del Solar\""
                + ", \"idsSedes\": [" + idKids + "], \"idsEspecialidades\": []}";

        mockMvc.perform(put("/api/especialistas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Rosa Del Solar"))
                .andExpect(jsonPath("$.sedes.length()").value(1))
                .andExpect(jsonPath("$.sedes[0].codigo").value("KI"))
                .andExpect(jsonPath("$.especialidades").isEmpty());

        // Las sedes de acceso de la cuenta siguen a las de atencion (ADR-094).
        Especialista especialista = especialistas.findConDetalleById(id).orElseThrow();
        Usuario cuenta = usuarios.findConRolesYSedesById(especialista.getUsuario().getId()).orElseThrow();
        assertThat(cuenta.getSedes()).extracting(Sede::getCodigo).containsExactly("KI");
        assertThat(especialista.getSedes()).extracting(Sede::getCodigo).containsExactly("KI");
    }

    @Test
    void laEdicionNoTocaLasCredenciales() throws Exception {
        long id = idDelCreado(cuerpoAlta("intacto", idAmerica, idPodologia));

        mockMvc.perform(put("/api/especialistas/" + id)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsSedes\": [" + idAmerica + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identificadorAcceso").value("intacto"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificadorAcceso\": \"intacto\", \"contrasena\": \"" + CONTRASENA + "\"}"))
                .andExpect(status().isOk());
    }

    // --- Activar / desactivar: la unica baja (ADR-090) ---

    @Test
    void desactivaYReactivaUnEspecialista() throws Exception {
        long id = idDelCreado(cuerpoAlta("ciclo.vida", idAmerica, idPodologia));
        String administrador = autorizacion(ADMINISTRADOR);

        mockMvc.perform(put("/api/especialistas/" + id + "/desactivar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        // Sigue en el listado, marcado como inactivo, para que su historial no desaparezca.
        mockMvc.perform(get("/api/especialistas").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].activo").value(false));

        mockMvc.perform(put("/api/especialistas/" + id + "/activar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void unEspecialistaDesactivadoNoPuedeIniciarSesion() throws Exception {
        long id = idDelCreado(cuerpoAlta("se.desactiva", idAmerica, idPodologia));
        mockMvc.perform(put("/api/especialistas/" + id + "/desactivar")
                .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificadorAcceso\": \"se.desactiva\", \"contrasena\": \"" + CONTRASENA + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("usuario_inactivo"));
    }

    // --- Catalogo de especialidades (ADR-060) ---

    @Test
    void listaLasEspecialidadesSembradasParaElFormulario() throws Exception {
        mockMvc.perform(get("/api/especialidades").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Podología')]").exists())
                .andExpect(jsonPath("$[?(@.nombre == 'Terapia general')]").exists());
    }

    @Test
    void sinAutenticacionNoSePuedenListarLasEspecialidades() throws Exception {
        mockMvc.perform(get("/api/especialidades")).andExpect(status().isUnauthorized());
    }

    // --- Utilidades ---

    private String cuerpoAlta(String identificadorAcceso, Long idSede, Long idEspecialidad) {
        return "{\"identificadorAcceso\": \"" + identificadorAcceso + "\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"nombres\": \"Ana\", \"apellidos\": \"Quispe\""
                + ", \"idsSedes\": [" + idSede + "], \"idsEspecialidades\": [" + idEspecialidad + "]}";
    }

    private long idDelCreado(String cuerpoAlta) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/especialistas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta))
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
