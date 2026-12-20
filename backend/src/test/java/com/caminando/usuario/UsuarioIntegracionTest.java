package com.caminando.usuario;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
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
 * API de cuentas de usuario de extremo a extremo (RF-01, RF-03; CU-02): alta,
 * listado, edicion, activar/desactivar, alcance por rol y catalogo de roles.
 *
 * <p>Usa las sedes y los roles reales sembrados por {@code
 * V2__datos_iniciales.sql} y {@code V3__sedes_iniciales.sql}. La clase es
 * transaccional, de modo que las cuentas que crea se deshacen al terminar
 * cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class UsuarioIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.usuarios";
    private static final String RECEPCION = "recepcion.usuarios";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idKids;
    private Long idRolRecepcion;
    private Long idRolEspecialista;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedePorCodigo("AM");
        Sede kids = sedePorCodigo("KI");
        idAmerica = america.getId();
        idKids = kids.getId();

        Rol rolRecepcion = rolPorNombre(RolSistema.RECEPCION);
        idRolRecepcion = rolRecepcion.getId();
        idRolEspecialista = rolPorNombre(RolSistema.ESPECIALISTA).getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(rolPorNombre(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(rolRecepcion);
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

    // --- Alta (CU-02) ---

    @Test
    void elAdministradorCreaUnUsuarioConRolYSede() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("nueva.recepcion", idRolRecepcion, idAmerica)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.identificadorAcceso").value("nueva.recepcion"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.roles[0].nombre").value("RECEPCION"))
                .andExpect(jsonPath("$.sedes[0].codigo").value("AM"));
    }

    @Test
    void elAltaAdmiteVariosRolesYSedes() throws Exception {
        String cuerpo = "{\"identificadorAcceso\": \"multi.rol\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"idsRoles\": [" + idRolRecepcion + ", " + idRolEspecialista + "]"
                + ", \"idsSedes\": [" + idAmerica + ", " + idKids + "]}";

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.sedes.length()").value(2));
    }

    @Test
    void elAltaSinNingunRolEsInvalida() throws Exception {
        String cuerpo = "{\"identificadorAcceso\": \"sin.rol\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"idsRoles\": []}";

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("idsRoles: es obligatorio al menos un rol"));
    }

    @Test
    void elAltaRechazaUnaContrasenaCorta() throws Exception {
        String cuerpo = "{\"identificadorAcceso\": \"clave.corta\", \"contrasena\": \"1234567\""
                + ", \"idsRoles\": [" + idRolRecepcion + "]}";

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("contrasena: debe tener entre 8 y 100 caracteres"));
    }

    @Test
    void elAltaRechazaUnIdentificadorYaRegistrado() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta(RECEPCION, idRolRecepcion, idAmerica)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("identificador_acceso_duplicado"));
    }

    @Test
    void elAltaRechazaUnRolInexistente() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("rol.invalido", 999999L, idAmerica)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("rol_no_encontrado"));
    }

    @Test
    void elAltaRechazaUnaSedeInexistente() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("sede.invalida", idRolRecepcion, 999999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("sede_no_encontrada"));
    }

    @Test
    void elAdministradorPuedeCrearUnaCuentaSinNingunaSede() throws Exception {
        // El Administrador no figura en usuario_sede (ADR-055): la sede es opcional.
        String cuerpo = "{\"identificadorAcceso\": \"otro.administrador\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"idsRoles\": [" + idRolRecepcion + "]}";

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sedes").isEmpty());
    }

    // --- Alcance por rol (RB-17) ---

    @Test
    void unRolDistintoDeAdministradorNoPuedeCrear() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoAlta("intento.recepcion", idRolRecepcion, idAmerica)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    @Test
    void unRolDistintoDeAdministradorNoPuedeListar() throws Exception {
        mockMvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden());
    }

    // --- Listado y consulta ---

    @Test
    void elListadoTraeLasCuentasConSusRolesYSedes() throws Exception {
        mockMvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.identificadorAcceso == '" + RECEPCION + "')].roles[0].nombre")
                        .value("RECEPCION"))
                .andExpect(jsonPath("$[?(@.identificadorAcceso == '" + RECEPCION + "')].sedes[0].codigo")
                        .value("AM"));
    }

    @Test
    void consultarUnUsuarioInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/usuarios/999999").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("usuario_no_encontrado"));
    }

    // --- Edicion ---

    @Test
    void editaElNombreLosRolesYLasSedes() throws Exception {
        long id = idDelCreado(cuerpoAlta("editable", idRolRecepcion, idAmerica));

        String cuerpo = "{\"nombres\": \"Ana\", \"apellidos\": \"Quispe\""
                + ", \"idsRoles\": [" + idRolEspecialista + "], \"idsSedes\": [" + idKids + "]}";

        mockMvc.perform(put("/api/usuarios/" + id)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombres").value("Ana"))
                .andExpect(jsonPath("$.apellidos").value("Quispe"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0].nombre").value("ESPECIALISTA"))
                .andExpect(jsonPath("$.sedes.length()").value(1))
                .andExpect(jsonPath("$.sedes[0].codigo").value("KI"));
    }

    @Test
    void laEdicionNoTocaElIdentificadorNiLaContrasena() throws Exception {
        long id = idDelCreado(cuerpoAlta("intacto", idRolRecepcion, idAmerica));

        mockMvc.perform(put("/api/usuarios/" + id)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsRoles\": [" + idRolRecepcion + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identificadorAcceso").value("intacto"));

        // Sigue pudiendo entrar con la misma contrasena original.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificadorAcceso\": \"intacto\", \"contrasena\": \"" + CONTRASENA + "\"}"))
                .andExpect(status().isOk());
    }

    // --- Activar / desactivar (sin eliminacion) ---

    @Test
    void desactivaYReactivaUnUsuario() throws Exception {
        long id = idDelCreado(cuerpoAlta("ciclo.vida", idRolRecepcion, idAmerica));
        String administrador = autorizacion(ADMINISTRADOR);

        mockMvc.perform(put("/api/usuarios/" + id + "/desactivar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(put("/api/usuarios/" + id + "/activar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void unUsuarioDesactivadoNoPuedeIniciarSesion() throws Exception {
        long id = idDelCreado(cuerpoAlta("se.desactiva", idRolRecepcion, idAmerica));
        mockMvc.perform(put("/api/usuarios/" + id + "/desactivar")
                .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"identificadorAcceso\": \"se.desactiva\", \"contrasena\": \"" + CONTRASENA + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("usuario_inactivo"));
    }

    // --- Errores generales ---

    @Test
    void sinAutenticacionLaApiDeUsuariosResponde401() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"));
    }

    // --- Catalogo de roles ---

    @Test
    void listaLosRolesSembradosParaElFormulario() throws Exception {
        mockMvc.perform(get("/api/roles").header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'ADMINISTRADOR')]").exists())
                .andExpect(jsonPath("$[?(@.nombre == 'RECEPCION')]").exists())
                .andExpect(jsonPath("$[?(@.nombre == 'ESPECIALISTA')]").exists())
                .andExpect(jsonPath("$[?(@.nombre == 'CAJA')]").exists());
    }

    @Test
    void sinAutenticacionNoSePuedenListarLosRoles() throws Exception {
        mockMvc.perform(get("/api/roles")).andExpect(status().isUnauthorized());
    }

    // --- Utilidades ---

    private String cuerpoAlta(String identificadorAcceso, Long idRol, Long idSede) {
        return "{\"identificadorAcceso\": \"" + identificadorAcceso + "\", \"contrasena\": \"" + CONTRASENA + "\""
                + ", \"idsRoles\": [" + idRol + "], \"idsSedes\": [" + idSede + "]}";
    }

    private long idDelCreado(String cuerpoAlta) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/usuarios")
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
