package com.caminando.audit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.security.RolSistema;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
 * Consulta del registro de auditoria de extremo a extremo (RF-22, CU-20;
 * ADR-109): filtros, orden, catalogo y alcance por rol.
 *
 * <p>Los registros se insertan directamente, sin pasar por una accion
 * auditada: lo que se prueba aqui es la lectura. El registro puede traer
 * filas de otras pruebas de la misma corrida (la clase es transaccional, pero
 * el registro compartido no se vacia), asi que cada prueba filtra por un
 * identificador de acceso propio en vez de contar el total.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class AuditoriaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.auditoria";
    private static final String RECEPCION = "recepcion.auditoria";
    /** Quien "hizo" las acciones registradas; no necesita cuenta (ADR-082). */
    private static final String AUDITADO = "auditado.prueba";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private RegistroAuditoriaRepository registros;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @BeforeEach
    void prepararDatos() {
        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(rolPorNombre(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(rolPorNombre(RolSistema.RECEPCION));
        usuarios.save(recepcion);

        // Tres acciones de la misma persona, en orden cronologico, sobre dos recursos.
        registros.save(new RegistroAuditoria(
                ahora.minus(2, ChronoUnit.DAYS), AUDITADO, "VENTA_REGISTRADA", "VENTA", 41L, "Venta de prueba"));
        registros.save(new RegistroAuditoria(
                ahora.minus(1, ChronoUnit.HOURS), AUDITADO, "VENTA_ANULADA", "VENTA", 41L, "Motivo: error"));
        registros.save(new RegistroAuditoria(
                ahora, AUDITADO, "CITA_ATENCION_REGISTRADA", "CITA", 7L, null));
    }

    private Rol rolPorNombre(RolSistema rol) {
        return roles.findByNombre(rol.nombre()).orElseThrow(
                () -> new IllegalStateException("Falta el rol " + rol.nombre() + " sembrado por V2."));
    }

    @Test
    void elAdministradorVeLasAccionesDeLaMasRecienteALaMasAntigua() throws Exception {
        mockMvc.perform(get("/api/auditoria")
                        .param("identificadorAcceso", AUDITADO)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.contenido[0].accion").value("CITA_ATENCION_REGISTRADA"))
                .andExpect(jsonPath("$.contenido[0].tipoRecurso").value("CITA"))
                .andExpect(jsonPath("$.contenido[0].idRecurso").value(7))
                .andExpect(jsonPath("$.contenido[0].identificadorAcceso").value(AUDITADO))
                .andExpect(jsonPath("$.contenido[1].accion").value("VENTA_ANULADA"))
                .andExpect(jsonPath("$.contenido[1].detalle").value("Motivo: error"))
                .andExpect(jsonPath("$.contenido[2].accion").value("VENTA_REGISTRADA"));
    }

    @Test
    void losFiltrosAcotanPorAccionRecursoYFecha() throws Exception {
        // Por accion: solo la anulacion.
        mockMvc.perform(get("/api/auditoria")
                        .param("identificadorAcceso", AUDITADO)
                        .param("accion", "VENTA_ANULADA")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].accion").value("VENTA_ANULADA"));

        // Por recurso concreto: las dos acciones sobre la venta 41.
        mockMvc.perform(get("/api/auditoria")
                        .param("identificadorAcceso", AUDITADO)
                        .param("tipoRecurso", "VENTA")
                        .param("idRecurso", "41")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));

        // Por fecha: desde hace un dia, queda fuera la de hace dos.
        mockMvc.perform(get("/api/auditoria")
                        .param("identificadorAcceso", AUDITADO)
                        .param("desde", ahora.minus(1, ChronoUnit.DAYS).toString())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));

        // El identificador coincide por fragmento y sin distinguir mayusculas.
        mockMvc.perform(get("/api/auditoria")
                        .param("identificadorAcceso", "AUDITADO.PRU")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3));
    }

    @Test
    void elCatalogoTraeLasAccionesYTiposDeRecursoQueExisten() throws Exception {
        mockMvc.perform(get("/api/auditoria/catalogo")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acciones[?(@ == 'VENTA_ANULADA')]").exists())
                .andExpect(jsonPath("$.acciones[?(@ == 'CITA_ATENCION_REGISTRADA')]").exists())
                .andExpect(jsonPath("$.tiposRecurso[?(@ == 'VENTA')]").exists())
                .andExpect(jsonPath("$.tiposRecurso[?(@ == 'CITA')]").exists());
    }

    @Test
    void unaFechaMalEscritaEsUnaSolicitudInvalidaYNoUnErrorDelServidor() throws Exception {
        mockMvc.perform(get("/api/auditoria")
                        .param("desde", "ayer")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.mensaje").value("El parámetro 'desde' no tiene un valor válido."));
    }

    @Test
    void recepcionNoConsultaLaAuditoria() throws Exception {
        mockMvc.perform(get("/api/auditoria")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));

        mockMvc.perform(get("/api/auditoria/catalogo")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden());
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
