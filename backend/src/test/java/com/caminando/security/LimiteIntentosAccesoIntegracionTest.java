package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Limite de intentos de inicio de sesion (decision del 2026-12-12): cinco
 * fallos seguidos bloquean el acceso 15 minutos, con aviso de los intentos que
 * quedan, el mismo exista o no la cuenta. La concurrencia esta en
 * {@link LimiteIntentosAccesoConcurrenciaIntegracionTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class LimiteIntentosAccesoIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.intentos";
    private static final String ADMINISTRADOR = "administrador.intentos";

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

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    private Long idRecepcion;

    @BeforeEach
    void prepararDatos() {
        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(sedes.findByCodigo("AM").orElseThrow());
        idRecepcion = usuarios.save(recepcion).getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);
    }

    @Test
    void cadaFalloAvisaLosIntentosQueQuedanYAlQuintoSeBloquea() throws Exception {
        login(RECEPCION, "mala").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("credenciales_invalidas"))
                .andExpect(jsonPath("$.mensaje").value("Usuario o contraseña incorrectos. Te quedan 4 intentos."));
        login(RECEPCION, "mala").andExpect(jsonPath("$.mensaje").value(
                "Usuario o contraseña incorrectos. Te quedan 3 intentos."));
        login(RECEPCION, "mala").andExpect(jsonPath("$.mensaje").value(
                "Usuario o contraseña incorrectos. Te quedan 2 intentos."));
        login(RECEPCION, "mala").andExpect(jsonPath("$.mensaje").value(
                "Usuario o contraseña incorrectos. Te queda 1 intento: si fallas, el acceso se bloquea 15 minutos."));

        login(RECEPCION, "mala")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "900"))
                .andExpect(jsonPath("$.codigo").value("acceso_bloqueado"))
                .andExpect(jsonPath("$.mensaje").value(
                        "Demasiados intentos fallidos. Por seguridad, el acceso está bloqueado: "
                                + "vuelve a intentarlo en 15 minutos."));

        // Bloqueado, ni la contrasena correcta entra: el bloqueo no dice si se acerto.
        login(RECEPCION, CONTRASENA)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codigo").value("acceso_bloqueado"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void unUsuarioInexistenteRecibeElMismoAvisoYTambienSeBloquea() throws Exception {
        for (int restantes = 4; restantes >= 2; restantes--) {
            login("no.existe", "mala").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value(
                            "Usuario o contraseña incorrectos. Te quedan " + restantes + " intentos."));
        }
        login("no.existe", "mala").andExpect(status().isUnauthorized());
        login("no.existe", "mala").andExpect(status().isTooManyRequests());
    }

    @Test
    void cambiarMayusculasOEspaciosNoDaIntentosNuevos() throws Exception {
        login(RECEPCION, "mala");
        login("Recepcion.Intentos", "mala");
        login("  RECEPCION.INTENTOS ", "mala").andExpect(jsonPath("$.mensaje").value(
                "Usuario o contraseña incorrectos. Te quedan 2 intentos."));
    }

    @Test
    void entrarBienDevuelveLosCincoIntentos() throws Exception {
        login(RECEPCION, "mala");
        login(RECEPCION, "mala");
        login(RECEPCION, CONTRASENA).andExpect(status().isOk());

        login(RECEPCION, "mala").andExpect(jsonPath("$.mensaje").value(
                "Usuario o contraseña incorrectos. Te quedan 4 intentos."));
    }

    @Test
    void elBloqueoDeUnUsuarioNoAfectaAOtro() throws Exception {
        bloquear(RECEPCION);
        login(ADMINISTRADOR, CONTRASENA).andExpect(status().isOk());
    }

    @Test
    void pasadoElBloqueoVuelveATenerLosCincoIntentos() throws Exception {
        bloquear(RECEPCION);
        // Los 15 minutos se cumplen: se adelanta el reloj de la fila.
        moverReloj("update intento_acceso set bloqueado_hasta = now() - interval '1 second',"
                + " ultimo_fallo = now() - interval '15 minutes' where identificador = ?", RECEPCION);

        login(RECEPCION, "mala").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Usuario o contraseña incorrectos. Te quedan 4 intentos."));
        login(RECEPCION, CONTRASENA).andExpect(status().isOk());
    }

    @Test
    void losFallosDeHaceMasDeQuinceMinutosYaNoCuentan() throws Exception {
        login(RECEPCION, "mala");
        login(RECEPCION, "mala");
        login(RECEPCION, "mala");
        moverReloj("update intento_acceso set ultimo_fallo = now() - interval '16 minutes'"
                + " where identificador = ?", RECEPCION);

        login(RECEPCION, "mala").andExpect(jsonPath("$.mensaje").value(
                "Usuario o contraseña incorrectos. Te quedan 4 intentos."));
    }

    @Test
    void elAdministradorVeElBloqueoYDesbloqueaLaCuenta() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        mockMvc.perform(get("/api/usuarios/" + idRecepcion).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$.bloqueadoHasta").doesNotExist());

        bloquear(RECEPCION);
        mockMvc.perform(get("/api/usuarios/" + idRecepcion).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$.bloqueadoHasta").isNotEmpty());

        mockMvc.perform(put("/api/usuarios/" + idRecepcion + "/desbloquear")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueadoHasta").doesNotExist());
        login(RECEPCION, CONTRASENA).andExpect(status().isOk());

        Integer auditados = jdbc.queryForObject(
                "select count(*) from registro_auditoria where accion = 'ACCESO_DESBLOQUEADO'"
                        + " and id_recurso = ?", Integer.class, idRecepcion);
        assertThat(auditados).isEqualTo(1);
    }

    @Test
    void soloLaAdministracionDesbloquea() throws Exception {
        bloquear(ADMINISTRADOR);
        // Recepcion, aunque este en sesion, no puede devolver intentos.
        mockMvc.perform(put("/api/usuarios/" + idRecepcion + "/desbloquear")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden());
        login(ADMINISTRADOR, CONTRASENA).andExpect(status().isTooManyRequests());
    }

    @Test
    void unIdentificadorDemasiadoLargoSeRechazaSinContar() throws Exception {
        login("x".repeat(101), "mala")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
        Integer filas = jdbc.queryForObject("select count(*) from intento_acceso where length(identificador) > 100",
                Integer.class);
        assertThat(filas).isZero();
    }

    /**
     * Cambia la fila por SQL. La prueba es una sola transaccion: se vuelca lo
     * pendiente antes y se vacia la cache de JPA despues, para que el login
     * siguiente lea la fila cambiada. {@code clock_timestamp()} y no {@code
     * now()}, que es la hora de inicio de la transaccion.
     */
    private void moverReloj(String sql, String identificador) {
        entityManager.flush();
        jdbc.update(sql.replace("now()", "clock_timestamp()"), identificador);
        entityManager.clear();
    }

    private void bloquear(String identificador) throws Exception {
        for (int i = 0; i < IntentoAcceso.MAXIMO_FALLIDOS; i++) {
            login(identificador, "mala");
        }
        login(identificador, CONTRASENA).andExpect(status().isTooManyRequests());
    }

    private ResultActions login(String identificador, String contrasena) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificadorAcceso\": \"" + identificador + "\", \"contrasena\": \"" + contrasena
                        + "\"}"));
    }

    private String autorizacion(String identificador) throws Exception {
        String cuerpo = login(identificador, CONTRASENA)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return "Bearer " + cuerpo.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
    }
}
