package com.caminando.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialidadRepository;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.repository.ProcedimientoRepository;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.math.BigDecimal;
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
 * Matriz fija de permisos por rol (RF-21; decisiones del equipo del
 * 2026-09-13, punto 14; ADR-117): Recepcion mantiene pacientes, agenda,
 * atencion, historia clinica, documentos, ventas y pagos; Caja pasa a
 * consultar (sin gestionar) pacientes, agenda, detalle de cita y ventas,
 * ademas de caja y reportes (ya probados en sus propios modulos); Caja queda
 * fuera de lo clinico, de inventario, de usuarios y del resto de pantallas de
 * Administracion. Administrador no se prueba aqui: ya tiene todo en el resto
 * de la suite. Especialista no cambia (ADR-091), tampoco se repite aqui.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class MatrizPermisosIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.matriz";
    private static final String RECEPCION = "recepcion.matriz";
    private static final String CAJA = "caja.matriz";
    private static final String PODOLOGO = "podologo.matriz";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private EspecialidadRepository especialidades;

    @Autowired
    private EspecialistaRepository especialistas;

    @Autowired
    private ProcedimientoRepository procedimientos;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idPodologo;
    private Long idPaciente;
    private Long idProcedimiento;
    private String administrador;
    private String recepcion;
    private String caja;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        idAmerica = america.getId();

        Usuario cuentaAdministrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        cuentaAdministrador.setNombres("Admin");
        cuentaAdministrador.getRoles().add(rol(RolSistema.ADMINISTRADOR));
        usuarios.save(cuentaAdministrador);

        Usuario cuentaRecepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        cuentaRecepcion.setNombres("Rocío");
        cuentaRecepcion.getRoles().add(rol(RolSistema.RECEPCION));
        cuentaRecepcion.getSedes().add(america);
        usuarios.save(cuentaRecepcion);

        Usuario cuentaCaja = new Usuario(CAJA, passwordEncoder.encode(CONTRASENA), true);
        cuentaCaja.setNombres("Carla");
        cuentaCaja.getRoles().add(rol(RolSistema.CAJA));
        cuentaCaja.getSedes().add(america);
        usuarios.save(cuentaCaja);

        Usuario cuentaPodologo = new Usuario(PODOLOGO, passwordEncoder.encode(CONTRASENA), true);
        cuentaPodologo.setNombres("Luis");
        cuentaPodologo.getRoles().add(rol(RolSistema.ESPECIALISTA));
        usuarios.save(cuentaPodologo);
        Especialista podologo = new Especialista(cuentaPodologo);
        podologo.getSedes().add(america);
        podologo.getEspecialidades().add(especialidad("Podología"));
        idPodologo = especialistas.save(podologo).getId();

        Procedimiento quiropodia = new Procedimiento("Quiropodia matriz", especialidad("Podología"));
        quiropodia.setPrecioReferencia(new BigDecimal("60.00"));
        idProcedimiento = procedimientos.save(quiropodia).getId();

        administrador = autorizacion(ADMINISTRADOR);
        recepcion = autorizacion(RECEPCION);
        caja = autorizacion(CAJA);

        idPaciente = idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Ana\", \"apellidos\": \"Quispe\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    // --- Pacientes: Caja consulta, no gestiona; Recepcion gestiona ---

    @Test
    void cajaConsultaPacientesPeroNoLosGestiona() throws Exception {
        mockMvc.perform(get("/api/pacientes").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/pacientes/" + idPaciente).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Sin\", \"apellidos\": \"Acceso\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/pacientes/" + idPaciente)
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\", \"apellidos\": \"Editada\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionSigueGestionandoPacientes() throws Exception {
        mockMvc.perform(get("/api/pacientes").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/pacientes/" + idPaciente)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\", \"apellidos\": \"Quispe Editada\"}"))
                .andExpect(status().isOk());
    }

    // --- Agenda y citas: Caja solo lectura; Recepcion gestiona todo ---

    @Test
    void cajaConsultaLaAgendaYElDetalleDeCitaPeroNoLasGestiona() throws Exception {
        long idCita = idDeLaCitaCreada(recepcion, "2031-06-02T14:00:00Z");

        mockMvc.perform(get("/api/citas?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCita("2031-06-02T15:00:00Z")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/citas/" + idCita + "/cancelar").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"EFECTIVO\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionSigueGestionandoCitasDePrincipioAFin() throws Exception {
        long idCita = idDeLaCitaCreada(recepcion, "2031-06-03T14:00:00Z");

        mockMvc.perform(get("/api/citas?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/citas/" + idCita + "/cancelar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());
    }

    // --- Ventas: Caja solo lectura; Recepcion gestiona ---

    @Test
    void cajaConsultaVentasPeroNoLasGestiona() throws Exception {
        long idProducto = idDelProductoCreado();

        mockMvc.perform(get("/api/ventas?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoVenta(idProducto)))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionSigueRegistrandoVentas() throws Exception {
        long idProducto = idDelProductoCreado();

        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoVenta(idProducto)))
                .andExpect(status().isCreated());
    }

    // --- Lo clinico: Caja queda fuera; Recepcion mantiene acceso ---

    @Test
    void cajaNoAccedeAHistoriaClinicaDocumentosAtencionNiRecetas() throws Exception {
        long idCita = idDeLaCitaCreada(recepcion, "2031-06-04T14:00:00Z");

        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica/documentos")
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/citas/" + idCita + "/atencion").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idProcedimiento + "]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/citas/" + idCita + "/atencion/recetas").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/planes-tratamiento")
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionMantieneAccesoALoClinico() throws Exception {
        long idCita = idDeLaCitaCreada(recepcion, "2031-06-05T14:00:00Z");

        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idProcedimiento + "]}"))
                .andExpect(status().isOk());
    }

    // --- Modulos exclusivos de Administracion: ni Caja ni Recepcion entran ---

    @Test
    void cajaNoAccedeAInventarioNiAUsuarios() throws Exception {
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden());
    }

    @Test
    void recepcionNoAccedeAInventarioUsuariosSedesAdministrativasParametrosNiAuditoria() throws Exception {
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/sedes/" + idAmerica).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/parametros").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auditoria").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
    }

    // --- Utilidades ---

    private String cuerpoCita(String inicio) {
        return "{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idPodologo
                + ", \"idPaciente\": " + idPaciente + ", \"fechaHoraInicio\": \"" + inicio + "\""
                + ", \"duracionMinutos\": 45}";
    }

    private long idDeLaCitaCreada(String autorizacion, String inicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoCita(inicio)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private long idDelProductoCreado() throws Exception {
        return idDe(mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Crema matriz\", \"unidad\": \"frasco\", \"uso\": \"VENTA\", "
                                + "\"precioVenta\": 10}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private String cuerpoVenta(long idProducto) {
        return "{\"idSede\": " + idAmerica + ", \"idPaciente\": null, \"lineas\": [{\"idProducto\": " + idProducto
                + ", \"cantidad\": 1}], \"metodoPago\": \"EFECTIVO\"}";
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    private Rol rol(RolSistema rol) {
        return roles.findByNombre(rol.nombre()).orElseThrow();
    }

    private static long idDe(String cuerpo) {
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
