package com.caminando.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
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
 * Jefe de area (reunion con el cliente del 2026-10-08, ADR-123): lo del
 * Administrador en una sola sede. Gestiona las cuentas y los especialistas de
 * su sede sin tocar las otras ni la administracion, regulariza su agenda y lo
 * que es de todas las sedes solo lo consulta. La caja cerrada se prueba en
 * {@code CierreCajaIntegracionTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class JefeDeAreaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.jefe";
    private static final String JEFE = "jefe.america";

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
    private Long idRecepcionAmerica;
    private Long idRecepcionCompartida;
    private Long idEspecialistaCompartido;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        Sede kids = sedes.findByCodigo("KI").orElseThrow();
        idAmerica = america.getId();
        idKids = kids.getId();

        cuenta(ADMINISTRADOR, RolSistema.ADMINISTRADOR);
        cuenta(JEFE, RolSistema.JEFE_AREA, america);
        cuenta("jefe.kids", RolSistema.JEFE_AREA, kids);
        idRecepcionAmerica = cuenta("recepcion.solo.america", RolSistema.RECEPCION, america).getId();
        idRecepcionCompartida = cuenta("recepcion.compartida", RolSistema.RECEPCION, america, kids).getId();
        cuenta("recepcion.solo.kids", RolSistema.RECEPCION, kids);

        Especialista compartido = new Especialista(cuenta("podologo.compartido", RolSistema.ESPECIALISTA, america, kids));
        compartido.getSedes().add(america);
        compartido.getSedes().add(kids);
        idEspecialistaCompartido = especialistas.save(compartido).getId();
    }

    // --- Cuentas ---

    @Test
    void veSoloLasCuentasDeSuSedeSinLaDelAdministrador() throws Exception {
        mockMvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, autorizacion(JEFE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.identificadorAcceso == 'recepcion.solo.america')]").exists())
                .andExpect(jsonPath("$[?(@.identificadorAcceso == 'recepcion.compartida')]").exists())
                .andExpect(jsonPath("$[?(@.identificadorAcceso == 'recepcion.solo.kids')]").doesNotExist())
                .andExpect(jsonPath("$[?(@.identificadorAcceso == 'jefe.kids')]").doesNotExist())
                .andExpect(jsonPath("$[?(@.identificadorAcceso == '" + ADMINISTRADOR + "')]").doesNotExist());
    }

    @Test
    void creaCuentasDeSuSedeSinRolesDeAdministracionNiSedesAjenas() throws Exception {
        String token = autorizacion(JEFE);
        long recepcion = idRol(RolSistema.RECEPCION);

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta("nueva.recepcion", recepcion, idAmerica)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta("recepcion.de.kids", recepcion, idKids)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta("otro.jefe", idRol(RolSistema.JEFE_AREA), idAmerica)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta("otro.admin", idRol(RolSistema.ADMINISTRADOR), idAmerica)))
                .andExpect(status().isForbidden());
    }

    @Test
    void enUnaCuentaCompartidaSoloPoneOQuitaSuSedeYNoLaDesactiva() throws Exception {
        String token = autorizacion(JEFE);
        long recepcion = idRol(RolSistema.RECEPCION);

        // Quitar Kids no es suyo.
        mockMvc.perform(put("/api/usuarios/" + idRecepcionCompartida)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(edicion(recepcion, idAmerica)))
                .andExpect(status().isForbidden());

        // Quitar America si; Kids se conserva.
        mockMvc.perform(put("/api/usuarios/" + idRecepcionCompartida)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(edicion(recepcion, idKids)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sedes.length()").value(1))
                .andExpect(jsonPath("$.sedes[0].id").value(idKids));

        // Desactivar afecta a todas sus sedes: solo a quien trabaja unicamente en la suya.
        mockMvc.perform(put("/api/usuarios/" + idRecepcionCompartida + "/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/usuarios/" + idRecepcionAmerica + "/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void enUnaCuentaCompartidaNoCambiaRolesNiRestableceLaContrasena() throws Exception {
        String token = autorizacion(JEFE);

        // Con la contrasena entraria a Kids como esa cuenta.
        mockMvc.perform(put("/api/usuarios/" + idRecepcionCompartida + "/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contrasenaNueva\": \"otra-contrasena-1\"}"))
                .andExpect(status().isForbidden());
        // Un rol nuevo tambien valdria en Kids.
        mockMvc.perform(put("/api/usuarios/" + idRecepcionCompartida)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Rocío\", \"idsRoles\": [" + idRol(RolSistema.RECEPCION) + ", "
                                + idRol(RolSistema.CAJA) + "], \"idsSedes\": " + lista(idAmerica, idKids) + "}"))
                .andExpect(status().isForbidden());

        // En la cuenta solo de su sede, si.
        mockMvc.perform(put("/api/usuarios/" + idRecepcionAmerica + "/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contrasenaNueva\": \"otra-contrasena-1\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void unJefeDeAreaTieneExactamenteUnaSede() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta("jefe.doble", idRol(RolSistema.JEFE_AREA), idAmerica, idKids)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("jefe_area_una_sede"));
    }

    // --- Especialistas ---

    @Test
    void editaAlEspecialistaCompartidoSinTocarLaOtraSedeYNoLoDesactiva() throws Exception {
        String token = autorizacion(JEFE);

        mockMvc.perform(put("/api/especialistas/" + idEspecialistaCompartido)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Luis\", \"apellidos\": \"Mendoza\", \"idsSedes\": [" + idAmerica
                                + "], \"idsEspecialidades\": []}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/especialistas/" + idEspecialistaCompartido)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Luis\", \"apellidos\": \"Mendoza\", \"idsSedes\": [" + idAmerica
                                + ", " + idKids + "], \"idsEspecialidades\": []}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Luis Mendoza"));

        mockMvc.perform(put("/api/especialistas/" + idEspecialistaCompartido + "/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());

        // El Jefe de Kids tambien lo ve: trabaja en su sede.
        mockMvc.perform(get("/api/especialistas/" + idEspecialistaCompartido)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("jefe.kids")))
                .andExpect(status().isOk());
    }

    // --- Agenda ---

    @Test
    void regularizaUnDiaPasadoSoloEnSuSede() throws Exception {
        Instant ayer = LocalDate.now(ZoneId.of("America/Lima"))
                .atStartOfDay(ZoneId.of("America/Lima"))
                .toInstant()
                .minus(1, ChronoUnit.DAYS)
                .plus(10, ChronoUnit.HOURS);
        String cuerpo = "{\"idEspecialista\": " + idEspecialistaCompartido + ", \"fechaHoraInicio\": \"" + ayer
                + "\", \"duracionMinutos\": 30, \"idSede\": ";

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(JEFE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo + idAmerica + "}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(JEFE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo + idKids + "}"))
                .andExpect(status().isForbidden());
    }

    // --- Lo de todas las sedes: solo lectura ---

    @Test
    void consultaLoGlobalPeroNoLoCambiaNiVeLaAuditoria() throws Exception {
        String token = autorizacion(JEFE);

        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/sedes/" + idAmerica).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/sedes/" + idKids + "/desactivar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/procedimientos/1/desactivar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/productos/1/desactivar").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auditoria").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
    }

    @Test
    void elInventarioEsSoloElDeSuSede() throws Exception {
        String token = autorizacion(JEFE);
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idKids).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
    }

    // --- Utilidades ---

    private Usuario cuenta(String identificador, RolSistema rol, Sede... sedesDeLaCuenta) {
        Usuario usuario = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        usuario.getRoles().add(rolPorNombre(rol));
        for (Sede sede : sedesDeLaCuenta) {
            usuario.getSedes().add(sede);
        }
        return usuarios.save(usuario);
    }

    private Rol rolPorNombre(RolSistema rol) {
        return roles.findByNombre(rol.nombre()).orElseThrow();
    }

    private long idRol(RolSistema rol) {
        return rolPorNombre(rol).getId();
    }

    private static String alta(String identificador, long idRol, Long... idsSedes) {
        return "{\"identificadorAcceso\": \"" + identificador + "\", \"contrasena\": \"" + CONTRASENA
                + "\", \"idsRoles\": [" + idRol + "], \"idsSedes\": " + lista(idsSedes) + "}";
    }

    private static String edicion(long idRol, Long... idsSedes) {
        return "{\"nombres\": \"Rocío\", \"idsRoles\": [" + idRol + "], \"idsSedes\": " + lista(idsSedes) + "}";
    }

    private static String lista(Long... ids) {
        return Arrays.toString(ids);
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
