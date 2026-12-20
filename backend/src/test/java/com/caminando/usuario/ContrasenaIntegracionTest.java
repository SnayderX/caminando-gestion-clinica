package com.caminando.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoria;
import com.caminando.audit.RegistroAuditoriaRepository;
import com.caminando.security.RolSistema;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.util.List;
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
 * Cambio de la propia contrasena y restablecimiento por el Administrador
 * (ADR-113), de extremo a extremo: despues del cambio el login solo funciona
 * con la nueva, y la auditoria nombra la cuenta sin guardar la contrasena.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class ContrasenaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String CONTRASENA_NUEVA = "otra-contrasena-nueva-2";
    private static final String ADMINISTRADOR = "administrador.contrasena";
    private static final String RECEPCION = "recepcion.contrasena";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private RegistroAuditoriaRepository auditoria;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idRecepcion;

    @BeforeEach
    void prepararDatos() {
        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(rolPorNombre(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(rolPorNombre(RolSistema.RECEPCION));
        idRecepcion = usuarios.save(recepcion).getId();
    }

    private Rol rolPorNombre(RolSistema rol) {
        return roles.findByNombre(rol.nombre()).orElseThrow(
                () -> new IllegalStateException("Falta el rol " + rol.nombre() + " sembrado por V2."));
    }

    // --- Cambio de la propia contrasena ---

    @Test
    void cualquierUsuarioCambiaSuContrasenaYDesdeEntoncesSoloEntraConLaNueva() throws Exception {
        mockMvc.perform(put("/api/cuenta/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCambio(CONTRASENA, CONTRASENA_NUEVA)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(RECEPCION, CONTRASENA)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(RECEPCION, CONTRASENA_NUEVA)))
                .andExpect(status().isOk());
    }

    @Test
    void elCambioDejaConstanciaEnLaAuditoriaSinLaContrasena() throws Exception {
        mockMvc.perform(put("/api/cuenta/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCambio(CONTRASENA, CONTRASENA_NUEVA)))
                .andExpect(status().isNoContent());

        List<RegistroAuditoria> registros = registrosDe(idRecepcion);
        assertThat(registros).hasSize(1);
        RegistroAuditoria registro = registros.get(0);
        assertThat(registro.getAccion()).isEqualTo("CONTRASENA_CAMBIADA");
        assertThat(registro.getIdentificadorAcceso()).isEqualTo(RECEPCION);
        assertThat(registro.getDetalle()).contains(RECEPCION);
        assertThat(registro.getDetalle()).doesNotContain(CONTRASENA, CONTRASENA_NUEVA);
        assertThat(usuarios.findById(idRecepcion).orElseThrow().getContrasenaHash())
                .doesNotContain(CONTRASENA_NUEVA);
    }

    @Test
    void conLaContrasenaActualIncorrectaNoCambiaNada() throws Exception {
        mockMvc.perform(put("/api/cuenta/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCambio("no-es-la-actual", CONTRASENA_NUEVA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("contrasena_actual_incorrecta"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(RECEPCION, CONTRASENA)))
                .andExpect(status().isOk());
        assertThat(registrosDe(idRecepcion)).isEmpty();
    }

    @Test
    void laContrasenaNuevaDebeTenerAlMenosOchoCaracteres() throws Exception {
        mockMvc.perform(put("/api/cuenta/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCambio(CONTRASENA, "corta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("contrasenaNueva: debe tener entre 8 y 100 caracteres"));
    }

    @Test
    void laContrasenaNuevaIgualALaActualSeRechaza() throws Exception {
        mockMvc.perform(put("/api/cuenta/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCambio(CONTRASENA, CONTRASENA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("contrasena_sin_cambio"));
    }

    @Test
    void sinAutenticacionNoSePuedeCambiarLaContrasena() throws Exception {
        mockMvc.perform(put("/api/cuenta/contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCambio(CONTRASENA, CONTRASENA_NUEVA)))
                .andExpect(status().isUnauthorized());
    }

    // --- Restablecimiento por el Administrador ---

    @Test
    void elAdministradorRestableceLaContrasenaDeOtraCuentaSinConocerLaAnterior() throws Exception {
        mockMvc.perform(put("/api/usuarios/" + idRecepcion + "/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoRestablecimiento(CONTRASENA_NUEVA)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(RECEPCION, CONTRASENA)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(RECEPCION, CONTRASENA_NUEVA)))
                .andExpect(status().isOk());

        List<RegistroAuditoria> registros = registrosDe(idRecepcion);
        assertThat(registros).hasSize(1);
        assertThat(registros.get(0).getAccion()).isEqualTo("CONTRASENA_RESTABLECIDA");
        assertThat(registros.get(0).getIdentificadorAcceso()).isEqualTo(ADMINISTRADOR);
        assertThat(registros.get(0).getDetalle()).contains(RECEPCION).doesNotContain(CONTRASENA_NUEVA);
    }

    @Test
    void unRolDistintoDeAdministradorNoPuedeRestablecer() throws Exception {
        mockMvc.perform(put("/api/usuarios/" + idRecepcion + "/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoRestablecimiento(CONTRASENA_NUEVA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    @Test
    void restablecerUnUsuarioInexistenteDevuelve404() throws Exception {
        mockMvc.perform(put("/api/usuarios/999999/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoRestablecimiento(CONTRASENA_NUEVA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("usuario_no_encontrado"));
    }

    @Test
    void elRestablecimientoTambienExigeOchoCaracteres() throws Exception {
        mockMvc.perform(put("/api/usuarios/" + idRecepcion + "/contrasena")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR, CONTRASENA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoRestablecimiento("corta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
    }

    // --- Utilidades ---

    private List<RegistroAuditoria> registrosDe(Long idUsuario) {
        return auditoria.findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc("USUARIO", idUsuario);
    }

    private static String cuerpoCambio(String actual, String nueva) {
        return "{\"contrasenaActual\": \"" + actual + "\", \"contrasenaNueva\": \"" + nueva + "\"}";
    }

    private static String cuerpoRestablecimiento(String nueva) {
        return "{\"contrasenaNueva\": \"" + nueva + "\"}";
    }

    private static String cuerpoLogin(String identificador, String contrasena) {
        return "{\"identificadorAcceso\": \"" + identificador + "\", \"contrasena\": \"" + contrasena + "\"}";
    }

    private String autorizacion(String identificador, String contrasena) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin(identificador, contrasena)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return "Bearer " + cuerpo.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
    }
}
