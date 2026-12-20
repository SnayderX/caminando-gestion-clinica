package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Verifica de extremo a extremo el nucleo de autenticacion y autorizacion:
 * login, uso del JWT, autorizacion por rol, alcance por sede, CORS y forma
 * uniforme de los errores.
 *
 * <p>Las rutas /api/pruebas existen solo en las pruebas: ejercitan las reglas
 * de seguridad sin anticipar endpoints de negocio todavia no aprobados.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import({PostgresTestcontainerConfig.class, SeguridadIntegracionTest.ControladorDePruebas.class})
class SeguridadIntegracionTest {

    private static final String CONTRASENA_RECEPCION = "recepcion-contrasena-1";
    private static final String IDENTIFICADOR_RECEPCION = "recepcion.america";
    private static final String IDENTIFICADOR_INACTIVO = "usuario.inactivo";
    private static final String IDENTIFICADOR_ADMINISTRADOR = "administrador.sin.sedes";
    private static final String ORIGEN_PERMITIDO = "http://localhost:5173";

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

    private Long idSedeAmerica;
    private Long idSedeLarco;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.save(new Sede("América", "AM-TEST"));
        Sede larco = sedes.save(new Sede("Larco", "LA-TEST"));
        idSedeAmerica = america.getId();
        idSedeLarco = larco.getId();

        Rol recepcion = roles.save(new Rol("Recepción-TEST"));

        Usuario usuario =
                new Usuario(IDENTIFICADOR_RECEPCION, passwordEncoder.encode(CONTRASENA_RECEPCION), true);
        usuario.getRoles().add(recepcion);
        usuario.getSedes().add(america);
        usuarios.save(usuario);

        Usuario inactivo =
                new Usuario(IDENTIFICADOR_INACTIVO, passwordEncoder.encode(CONTRASENA_RECEPCION), false);
        inactivo.getRoles().add(recepcion);
        inactivo.getSedes().add(america);
        usuarios.save(inactivo);

        // Administrador sin ninguna fila en usuario_sede (ADR-055).
        Rol administrador = roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow();
        Usuario usuarioAdministrador = new Usuario(
                IDENTIFICADOR_ADMINISTRADOR, passwordEncoder.encode(CONTRASENA_RECEPCION), true);
        usuarioAdministrador.getRoles().add(administrador);
        usuarios.save(usuarioAdministrador);
    }

    private static String credenciales(String identificador, String contrasena) {
        return "{\"identificadorAcceso\": \"" + identificador + "\", \"contrasena\": \"" + contrasena + "\"}";
    }

    private String tokenDeRecepcion() throws Exception {
        return tokenDe(IDENTIFICADOR_RECEPCION);
    }

    private String tokenDeAdministrador() throws Exception {
        return tokenDe(IDENTIFICADOR_ADMINISTRADOR);
    }

    private String tokenDe(String identificador) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(identificador, CONTRASENA_RECEPCION)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return cuerpo.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
    }

    @Test
    void laContrasenaSeAlmacenaSoloComoHash() {
        Usuario usuario =
                usuarios.findConAutorizacionByIdentificadorAcceso(IDENTIFICADOR_RECEPCION).orElseThrow();

        assertThat(usuario.getContrasenaHash()).isNotEqualTo(CONTRASENA_RECEPCION);
        assertThat(usuario.getContrasenaHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches(CONTRASENA_RECEPCION, usuario.getContrasenaHash())).isTrue();
    }

    @Test
    void elLoginDevuelveTokenRolesYSedes() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(IDENTIFICADOR_RECEPCION, CONTRASENA_RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").isNotEmpty())
                .andExpect(jsonPath("$.usuario.identificadorAcceso").value(IDENTIFICADOR_RECEPCION))
                .andExpect(jsonPath("$.usuario.roles[0]").value("Recepción-TEST"))
                .andExpect(jsonPath("$.usuario.sedes[0].codigo").value("AM-TEST"))
                .andExpect(content().string(not(containsString(CONTRASENA_RECEPCION))))
                .andExpect(content().string(not(containsString("bcrypt"))));
    }

    @Test
    void elLoginRechazaCredencialesInvalidas() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(IDENTIFICADOR_RECEPCION, "contrasena-equivocada")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("credenciales_invalidas"))
                .andExpect(jsonPath("$.estado").value(401))
                .andExpect(jsonPath("$.ruta").value("/api/auth/login"));
    }

    @Test
    void elLoginNoDistingueUsuarioInexistenteDeContrasenaIncorrecta() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales("no.existe", CONTRASENA_RECEPCION)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("credenciales_invalidas"));
    }

    @Test
    void elLoginRechazaUsuariosInactivos() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(IDENTIFICADOR_INACTIVO, CONTRASENA_RECEPCION)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("usuario_inactivo"));
    }

    @Test
    void elLoginValidaLaSolicitud() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(IDENTIFICADOR_RECEPCION, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("contrasena: es obligatoria"));
    }

    @Test
    void sinTokenLaApiResponde401Uniforme() throws Exception {
        mockMvc.perform(get("/api/auth/yo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"))
                .andExpect(jsonPath("$.ruta").value("/api/auth/yo"));
    }

    @Test
    void conTokenInvalidoLaApiResponde401Uniforme() throws Exception {
        mockMvc.perform(get("/api/auth/yo").header(HttpHeaders.AUTHORIZATION, "Bearer token.no.valido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"));
    }

    @Test
    void elTokenDaAccesoAlContextoDelUsuarioAutenticado() throws Exception {
        mockMvc.perform(
                        get("/api/auth/yo").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDeRecepcion()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identificadorAcceso").value(IDENTIFICADOR_RECEPCION))
                .andExpect(jsonPath("$.roles[0]").value("Recepción-TEST"))
                .andExpect(jsonPath("$.sedes[0].id").value(idSedeAmerica));
    }

    @Test
    void elTokenPermiteConsumirUnaRutaProtegida() throws Exception {
        mockMvc.perform(get("/api/pruebas/protegido")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDeRecepcion()))
                .andExpect(status().isOk())
                .andExpect(content().string(IDENTIFICADOR_RECEPCION));
    }

    @Test
    void elRolInsuficienteRecibe403Uniforme() throws Exception {
        mockMvc.perform(get("/api/pruebas/solo-administrador")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDeRecepcion()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    @Test
    void permiteOperarSobreLaSedeAsignada() throws Exception {
        mockMvc.perform(get("/api/pruebas/sedes/" + idSedeAmerica)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDeRecepcion()))
                .andExpect(status().isOk());
    }

    @Test
    void rechazaOperarSobreUnaSedeNoAsignada() throws Exception {
        mockMvc.perform(get("/api/pruebas/sedes/" + idSedeLarco)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDeRecepcion()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void elAdministradorOperaSobreCualquierSedeSinEstarEnUsuarioSede() throws Exception {
        String token = tokenDeAdministrador();

        mockMvc.perform(get("/api/auth/yo").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.sedes").isEmpty());

        mockMvc.perform(get("/api/pruebas/sedes/" + idSedeAmerica)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/pruebas/sedes/" + idSedeLarco)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void aceptaLaPeticionPreviaDeCorsDesdeElOrigenPermitido() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, ORIGEN_PERMITIDO)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ORIGEN_PERMITIDO));
    }

    @Test
    void rechazaLaPeticionPreviaDeCorsDesdeUnOrigenNoPermitido() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://origen.no.permitido")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    /** Registra las rutas de prueba solo para esta clase. */
    @TestConfiguration
    static class ControladorDePruebas {

        @Bean
        RutasDePrueba rutasDePrueba(ContextoSeguridad contexto) {
            return new RutasDePrueba(contexto);
        }
    }

    @RestController
    @RequestMapping("/api/pruebas")
    static class RutasDePrueba {

        private final ContextoSeguridad contexto;

        RutasDePrueba(ContextoSeguridad contexto) {
            this.contexto = contexto;
        }

        @GetMapping("/protegido")
        String protegido() {
            return contexto.exigirUsuarioActual().getUsername();
        }

        @GetMapping("/solo-administrador")
        @PreAuthorize("hasRole('ADMINISTRADOR')")
        String soloAdministrador() {
            return "administracion";
        }

        @GetMapping("/sedes/{idSede}")
        String operarEnSede(@PathVariable Long idSede) {
            contexto.exigirAccesoASede(idSede);
            return "sede " + idSede;
        }
    }
}
