package com.caminando.procedimiento;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.repository.EspecialidadRepository;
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
 * Catalogo de procedimientos de extremo a extremo (Fase 2, RF-23, CU-17;
 * ADR-097): alta por especialidad, duplicados, listado con y sin inactivos,
 * edicion, desactivar y alcance por rol.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class ProcedimientoIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.procedimientos";
    private static final String RECEPCION = "recepcion.procedimientos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private EspecialidadRepository especialidades;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idPodologia;
    private Long idFisioterapia;

    @BeforeEach
    void prepararDatos() {
        idPodologia = especialidadSembrada("Podología").getId();
        idFisioterapia = especialidadSembrada("Terapia general").getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        usuarios.save(recepcion);
    }

    private Especialidad especialidadSembrada(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta la especialidad " + nombre + " sembrada por V9."));
    }

    @Test
    void elAdministradorCreaUnProcedimientoConDuracionYPrecio() throws Exception {
        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Quiropodia", idPodologia, 45, "60.00")))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.nombre").value("Quiropodia"))
                .andExpect(jsonPath("$.especialidades[0].nombre").value("Podología"))
                .andExpect(jsonPath("$.duracionSugeridaMinutos").value(45))
                .andExpect(jsonPath("$.precioReferencia").value(60.00))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void laDuracionYElPrecioSonOpcionalesPeroNoNegativos() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);

        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Sin precio\", \"idsEspecialidades\": [" + idPodologia + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioReferencia").doesNotExist());

        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Negativo", idPodologia, 0, "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles.length()").value(2));
    }

    @Test
    void elMismoNombreSeRechazaAunqueSeaDeOtraEspecialidad() throws Exception {
        // Reunion del 2026-09-04 (cambia RB-27): el mismo procedimiento es una
        // sola fila con varias especialidades, no una fila por especialidad.
        String administrador = autorizacion(ADMINISTRADOR);
        crear(administrador, "Masaje", idPodologia);

        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Masaje", idFisioterapia, null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("procedimiento_duplicado"));
    }

    @Test
    void unProcedimientoConVariasEspecialidadesSaleEnElFiltroDeCadaUna() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Láser\", \"idsEspecialidades\": ["
                                + idPodologia + ", " + idFisioterapia + ", " + idPodologia + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especialidades.length()").value(2));

        mockMvc.perform(get("/api/procedimientos").param("idEspecialidad", String.valueOf(idFisioterapia))
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Láser')]").exists());
        mockMvc.perform(get("/api/procedimientos").param("idEspecialidad", String.valueOf(idPodologia))
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Láser')]").exists());

        // Sin ninguna especialidad no hay procedimiento.
        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Sin especialidad\", \"idsEspecialidades\": []}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unaEspecialidadInexistenteDevuelve404() throws Exception {
        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Otro", 999999L, null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("especialidad_no_encontrada"));
    }

    @Test
    void recepcionListaPeroNoGestiona() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        crear(administrador, "Curación", idPodologia);
        String recepcion = autorizacion(RECEPCION);

        mockMvc.perform(get("/api/procedimientos").param("idEspecialidad", String.valueOf(idPodologia))
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Curación')]").exists());
        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Intento", idPodologia, null, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    @Test
    void editarCambiaNombreEspecialidadDuracionYPrecio() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long id = crear(administrador, "Editable", idPodologia);

        mockMvc.perform(put("/api/procedimientos/" + id)
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("Editado", idFisioterapia, 30, "80.50")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Editado"))
                .andExpect(jsonPath("$.especialidades[0].nombre").value("Terapia general"))
                .andExpect(jsonPath("$.duracionSugeridaMinutos").value(30))
                .andExpect(jsonPath("$.precioReferencia").value(80.50));
    }

    @Test
    void desactivarLoSacaDelListadoSalvoQueSePidanLosInactivos() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long id = crear(administrador, "Temporal", idPodologia);

        mockMvc.perform(put("/api/procedimientos/" + id + "/desactivar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(get("/api/procedimientos").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").doesNotExist());
        mockMvc.perform(get("/api/procedimientos").param("incluirInactivos", "true")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].activo").value(false));

        mockMvc.perform(put("/api/procedimientos/" + id + "/activar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void consultarUnoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/procedimientos/999999").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("procedimiento_no_encontrado"));
    }

    // --- Utilidades ---

    private static String cuerpo(String nombre, Long idEspecialidad, Integer duracion, String precio) {
        return "{\"nombre\": \"" + nombre + "\", \"idsEspecialidades\": [" + idEspecialidad + "]"
                + ", \"duracionSugeridaMinutos\": " + duracion + ", \"precioReferencia\": " + precio + "}";
    }

    private long crear(String autorizacion, String nombre, Long idEspecialidad) throws Exception {
        String respuesta = mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(nombre, idEspecialidad, null, null)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(respuesta.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private String autorizacion(String identificador) throws Exception {
        String respuesta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificadorAcceso\": \"" + identificador
                                + "\", \"contrasena\": \"" + CONTRASENA + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return "Bearer " + respuesta.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
    }
}
