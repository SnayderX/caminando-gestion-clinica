package com.caminando.historialanterior;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historial del sistema anterior (ADR-129): la ficha lo lista de la visita mas
 * reciente a la mas antigua, con lo cobrado, y pasa por la misma puerta que la
 * historia clinica (Caja no entra; otro grupo de sedes no lo ve). Las filas se
 * insertan con SQL porque la aplicacion no las crea: las carga la migracion.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class HistorialAnteriorIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION_AMERICA = "recepcion.america.anterior";
    private static final String RECEPCION_LARCO = "recepcion.larco.anterior";
    private static final String CAJA_AMERICA = "caja.america.anterior";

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

    private Long idAmerica;
    private Long idKids;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();
        idKids = sedes.findByCodigo("KI").orElseThrow().getId();
        usuarios.save(cuenta(RECEPCION_AMERICA, RolSistema.RECEPCION, america));
        usuarios.save(cuenta(RECEPCION_LARCO, RolSistema.RECEPCION, sedes.findByCodigo("LA").orElseThrow()));
        usuarios.save(cuenta(CAJA_AMERICA, RolSistema.CAJA, america));
    }

    @Test
    void laFichaListaLasVisitasDeLaMasRecienteALaMasAntiguaConLoCobrado() throws Exception {
        String recepcion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = crearPaciente(recepcion);
        long conHora = visita(idPaciente, idAmerica, "2024-03-10", "10:30", "ATENDIDA", "ATENDIDO", "45.00");
        servicio(conHora, "QUIROPODIA", "1", "45.00");
        long sinHora = visita(idPaciente, idKids, "2024-03-10", null, "ATENDIDA", null, "500.00");
        servicio(sinHora, "ESTUDIO DE BIOMECANICA", "1", "150.00");
        servicio(sinHora, "PLANTILLA ORTOPEDICA", "1", "350.00");
        long noVino = visita(idPaciente, idAmerica, "2025-01-05", "09:00", "NO_ASISTIO", "PENDIENTE", null);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(noVino))
                .andExpect(jsonPath("$[0].estado").value("NO_ASISTIO"))
                .andExpect(jsonPath("$[0].estadoOriginal").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].servicios").isEmpty())
                // El mismo dia, la que tiene hora primero; la atencion sin cita, al final.
                .andExpect(jsonPath("$[1].id").value(conHora))
                .andExpect(jsonPath("$[1].hora").value("10:30:00"))
                .andExpect(jsonPath("$[1].especialista").value("ANA PEREZ"))
                .andExpect(jsonPath("$[2].id").value(sinHora))
                .andExpect(jsonPath("$[2].hora").doesNotExist())
                .andExpect(jsonPath("$[2].sede.codigo").value("KI"))
                .andExpect(jsonPath("$[2].total").value(500.00))
                .andExpect(jsonPath("$[2].servicios.length()").value(2))
                .andExpect(jsonPath("$[2].servicios[0].descripcion").value("ESTUDIO DE BIOMECANICA"))
                .andExpect(jsonPath("$[2].servicios[1].importe").value(350.00));
    }

    @Test
    void unPacienteSinHistorialAnteriorDevuelveUnaListaVacia() throws Exception {
        String recepcion = autorizacion(RECEPCION_AMERICA);
        long idPaciente = crearPaciente(recepcion);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void niCajaNiOtroGrupoDeSedesVenElHistorialAnterior() throws Exception {
        long idPaciente = crearPaciente(autorizacion(RECEPCION_AMERICA));
        visita(idPaciente, idAmerica, "2024-03-10", "10:30", "ATENDIDA", "ATENDIDO", "45.00");

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA_AMERICA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_LARCO)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    private long visita(
            long idPaciente, Long idSede, String fecha, String hora, String estado, String original, String total) {
        return jdbc.queryForObject(
                """
                insert into historial_anterior
                    (paciente_id, sede_id, fecha, hora, especialista, estado, estado_original, total, cita_anterior_id)
                values (?, ?, cast(? as date), cast(? as time), 'ANA PEREZ', ?, ?, cast(? as numeric),
                        (select coalesce(max(cita_anterior_id), 0) + 1 from historial_anterior))
                returning id
                """,
                Long.class, idPaciente, idSede, fecha, hora, estado, original, total);
    }

    private void servicio(long idVisita, String descripcion, String cantidad, String precio) {
        jdbc.update(
                """
                insert into historial_anterior_servicio (historial_anterior_id, descripcion, cantidad, precio, importe)
                values (?, ?, cast(? as numeric), cast(? as numeric), cast(? as numeric) * cast(? as numeric))
                """,
                idVisita, descripcion, cantidad, precio, cantidad, precio);
    }

    private static String ruta(long idPaciente) {
        return "/api/pacientes/" + idPaciente + "/historial-anterior";
    }

    private Usuario cuenta(String identificador, RolSistema rol, Sede sede) {
        Usuario usuario = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        usuario.getRoles().add(roles.findByNombre(rol.nombre()).orElseThrow());
        usuario.getSedes().add(sede);
        return usuario;
    }

    private long crearPaciente(String autorizacion) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"apellidos\": \"Quispe\"}"))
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
