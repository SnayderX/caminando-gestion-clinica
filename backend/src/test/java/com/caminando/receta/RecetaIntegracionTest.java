package com.caminando.receta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.domain.UsoProducto;
import com.caminando.inventario.repository.ProductoRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Period;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recetas de Fase 2 (ADR-097, ADR-101; RF-16, CU-14, RB-33): se emiten desde
 * la atencion, generan un PDF que queda en la historia como documento RECETA
 * vinculado a la atencion (con diagnostico, edad y recomendaciones, pedidos
 * por el cliente el 2026-09-04), las firma el especialista de la cita, y son
 * inmutables: ni se editan ni se eliminan.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class RecetaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.receta";
    private static final String PODOLOGO = "podologo.receta";
    private static final String OTRO_PODOLOGO = "otro.podologo.receta";

    private static final String RECETA_VALIDA = "{\"lineas\": ["
            + "{\"medicamento\": \"Ibuprofeno 400 mg\", \"dosis\": \"1 tableta\", \"frecuencia\": \"cada 8 horas\","
            + " \"duracion\": \"5 días\"},"
            + "{\"medicamento\": \"Crema de urea 10%\", \"frecuencia\": \"2 veces al día\"}],"
            + " \"indicaciones\": \"Tomar con alimentos. Calzado ancho.\","
            + " \"recomendaciones\": \"Mantener el pie seco y volver en dos semanas.\"}";
    private static final LocalDate NACIMIENTO = LocalDate.of(1990, 1, 1);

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ProductoRepository productos;

    private Long idAmerica;
    private Long idPodologo;
    private Long idPaciente;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();
        Especialidad podologia = especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals("Podología"))
                .findFirst()
                .orElseThrow();

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        idPodologo = especialista(PODOLOGO, "Luis", america, podologia).getId();
        especialista(OTRO_PODOLOGO, "Marta", america, podologia);

        idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));
    }

    @Test
    void emiteLaRecetaYElPdfQuedaEnLaHistoriaComoDocumentoReceta() throws Exception {
        String podologo = autorizacion(PODOLOGO);
        long idCita = idDeLaCitaAtendida(podologo, "2031-03-02T14:00:00Z");

        String cuerpo = mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RECETA_VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idCita").value(idCita))
                .andExpect(jsonPath("$.idPaciente").value(idPaciente))
                .andExpect(jsonPath("$.especialista.nombre").value("Luis"))
                .andExpect(jsonPath("$.emitidaPor").value("Luis"))
                .andExpect(jsonPath("$.lineas.length()").value(2))
                .andExpect(jsonPath("$.lineas[0].medicamento").value("Ibuprofeno 400 mg"))
                .andExpect(jsonPath("$.lineas[1].dosis").doesNotExist())
                .andExpect(jsonPath("$.indicaciones").value("Tomar con alimentos. Calzado ancho."))
                .andExpect(jsonPath("$.recomendaciones").value("Mantener el pie seco y volver en dos semanas."))
                .andExpect(jsonPath("$.nombreArchivo").value(org.hamcrest.Matchers.endsWith(".pdf")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long idDocumento = Long.parseLong(cuerpo.replaceAll(".*\"idDocumento\"\\s*:\\s*(\\d+).*", "$1"));

        // El listado de la atencion la trae.
        mockMvc.perform(get(ruta(idCita)).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idDocumento").value(idDocumento));

        // En la historia figura como documento RECETA de esa atencion, y su contenido es un PDF real.
        mockMvc.perform(get(rutaDocumentos()).header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(idDocumento))
                .andExpect(jsonPath("$[0].tipo").value("RECETA"))
                .andExpect(jsonPath("$[0].tipoContenido").value("application/pdf"))
                .andExpect(jsonPath("$[0].idAtencion").isNumber());
        byte[] pdf = mockMvc.perform(get(rutaDocumentos() + "/" + idDocumento + "/contenido")
                        .header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(1000);

        // El PDF imprime el diagnostico de la atencion, la edad del paciente y las recomendaciones.
        String texto = new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);
        int edad = Period.between(NACIMIENTO, LocalDate.now()).getYears();
        assertThat(texto)
                .contains("Onicocriptosis")
                .contains(edad + " años")
                .contains("RECOMENDACIONES")
                .contains("Mantener el pie seco y volver en dos semanas.");
    }

    /**
     * Receta con productos de venta (decision del 2026-12-10): la linea lleva
     * el producto y la cantidad, con el nombre del catalogo; un insumo que no
     * se vende no entra.
     */
    @Test
    void laRecetaLlevaProductosDeVentaConSuCantidad() throws Exception {
        Producto crema = productos.save(new Producto("Crema podológica de prueba", "frasco", UsoProducto.VENTA));
        Producto gasa = productos.save(new Producto("Gasa de prueba", "paquete", UsoProducto.INSUMO));
        String podologo = autorizacion(PODOLOGO);
        long idCita = idDeLaCitaAtendida(podologo, "2031-03-04T14:00:00Z");

        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\": [{\"medicamento\": \"crema\", \"idProducto\": " + crema.getId()
                                + ", \"cantidad\": 2, \"frecuencia\": \"cada noche\"},"
                                + " {\"medicamento\": \"Ibuprofeno 400 mg\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas[0].medicamento").value("Crema podológica de prueba"))
                .andExpect(jsonPath("$.lineas[0].idProducto").value(crema.getId()))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(2))
                .andExpect(jsonPath("$.lineas[1].idProducto").doesNotExist())
                .andExpect(jsonPath("$.lineas[1].cantidad").doesNotExist());

        // Recepcion la ve para vender esos productos.
        mockMvc.perform(get(ruta(idCita)).header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lineas[0].cantidad").value(2));

        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\": [{\"medicamento\": \"gasa\", \"idProducto\": " + gasa.getId() + "}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("producto_no_aplicable"));
    }

    @Test
    void exigeAlMenosUnMedicamentoYUnaAtencionRegistrada() throws Exception {
        String podologo = autorizacion(PODOLOGO);
        long idCita = idDeLaCitaAtendida(podologo, "2031-03-02T14:00:00Z");

        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\": [], \"indicaciones\": \"Reposo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\": [{\"medicamento\": \"  \"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));

        // Una cita todavia pendiente no tiene atencion de la que emitir.
        long pendiente = idDeLaCitaCreada(autorizacion(RECEPCION), "2031-03-09T14:00:00Z");
        mockMvc.perform(post(ruta(pendiente))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RECETA_VALIDA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("atencion_no_encontrada"));
    }

    @Test
    void laFirmaElEspecialistaDeLaCitaYRecepcionPuedeCargarlaEnSuNombre() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaAtendida(autorizacion(PODOLOGO), "2031-03-02T14:00:00Z");

        // Otro especialista no firma por el de la cita.
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(OTRO_PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RECETA_VALIDA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));

        // Recepcion la carga; la receta sigue llevando al especialista de la cita.
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RECETA_VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especialista.nombre").value("Luis"))
                .andExpect(jsonPath("$.emitidaPor").value("Rocío"));

        // Corregir es emitir otra: la atencion acumula las dos.
        mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\": [{\"medicamento\": \"Paracetamol 500 mg\"}]}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get(ruta(idCita)).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].lineas[0].medicamento").value("Paracetamol 500 mg"));
    }

    @Test
    void unaRecetaNoSeEliminaNiSeSubeAMano() throws Exception {
        String podologo = autorizacion(PODOLOGO);
        long idCita = idDeLaCitaAtendida(podologo, "2031-03-02T14:00:00Z");
        String cuerpo = mockMvc.perform(post(ruta(idCita))
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RECETA_VALIDA))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long idDocumento = Long.parseLong(cuerpo.replaceAll(".*\"idDocumento\"\\s*:\\s*(\\d+).*", "$1"));

        mockMvc.perform(delete(rutaDocumentos() + "/" + idDocumento).header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("documento_no_eliminable"));
        mockMvc.perform(get(rutaDocumentos()).header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(jsonPath("$[0].id").value(idDocumento));

        mockMvc.perform(multipart(rutaDocumentos())
                        .file(new MockMultipartFile("archivo", "receta.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                        .param("tipo", "RECETA")
                        .header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("documento_invalido"));
    }

    // --- Utilidades ---

    private static String ruta(long idCita) {
        return "/api/citas/" + idCita + "/atencion/recetas";
    }

    private String rutaDocumentos() {
        return "/api/pacientes/" + idPaciente + "/historia-clinica/documentos";
    }

    private Especialista especialista(String identificador, String nombres, Sede sede, Especialidad especialidad) {
        Usuario cuenta = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres(nombres);
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista especialista = new Especialista(cuenta);
        especialista.getSedes().add(sede);
        especialista.getEspecialidades().add(especialidad);
        return especialistas.save(especialista);
    }

    private static long idDe(String cuerpo) {
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private long idDelPacienteCreado(String autorizacion) throws Exception {
        return idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Ana\","
                                + " \"apellidos\": \"Pérez\", \"dni\": \"12345678\","
                                + " \"fechaNacimiento\": \"" + NACIMIENTO + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private long idDeLaCitaCreada(String autorizacion, String fechaHoraInicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica
                                + ", \"idEspecialista\": " + idPodologo
                                + ", \"idPaciente\": " + idPaciente
                                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                                + ", \"duracionMinutos\": 30}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    /** Una cita ya atendida por el podologo, que es desde donde se emite la receta. */
    private long idDeLaCitaAtendida(String autorizacionEspecialista, String fechaHoraInicio) throws Exception {
        long idCita = idDeLaCitaCreada(autorizacion(RECEPCION), fechaHoraInicio);
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacionEspecialista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diagnostico\": \"Onicocriptosis\"}"))
                .andExpect(status().isOk());
        return idCita;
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
