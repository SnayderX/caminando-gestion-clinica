package com.caminando.documento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoria;
import com.caminando.audit.RegistroAuditoriaRepository;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Documentos clinicos de extremo a extremo: subida, listado, descarga,
 * eliminacion auditada y rechazo de los archivos no admitidos (RF-14, RF-15,
 * RF-22, RB-19, ADR-034, ADR-044).
 *
 * <p>La clase es transaccional, de modo que las filas se deshacen al terminar
 * cada prueba. Los archivos escritos en disco por la subida no se deshacen: van
 * a la carpeta de documentos configurada, que esta fuera de Git.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class DocumentoClinicoIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION_AMERICA = "recepcion.america.documentos";

    /** Cabecera minima de un PDF, para que el contenido no sea texto suelto. */
    private static final byte[] PDF = "%PDF-1.4\nCaminando\n%%EOF\n".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private RegistroAuditoriaRepository auditoria;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private String autorizacion;
    private long idPaciente;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        idAmerica = america.getId();

        Usuario recepcion = new Usuario(RECEPCION_AMERICA, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        autorizacion = autorizacion(RECEPCION_AMERICA);
        idPaciente = idDelPacienteCreado();
    }

    @Test
    void subeUnDocumentoYLoDevuelveEnElListado() throws Exception {
        subir("EXAMEN", "informe.pdf", MediaType.APPLICATION_PDF_VALUE, PDF)
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.tipo").value("EXAMEN"))
                .andExpect(jsonPath("$.nombreArchivo").value("informe.pdf"))
                .andExpect(jsonPath("$.tipoContenido").value("application/pdf"))
                .andExpect(jsonPath("$.tamanoBytes").value(PDF.length))
                .andExpect(jsonPath("$.subidoEn").isNotEmpty());

        mockMvc.perform(get(ruta()).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreArchivo").value("informe.pdf"));
    }

    /** La fotografia no es una entidad aparte: se distingue por el tipo (ADR-034). */
    @Test
    void aceptaLasTresCategoriasClinicas() throws Exception {
        subir("EXAMEN", "informe.pdf", MediaType.APPLICATION_PDF_VALUE, PDF)
                .andExpect(status().isCreated());
        subir("FOTOGRAFIA", "pie.jpg", MediaType.IMAGE_JPEG_VALUE, PDF)
                .andExpect(status().isCreated());
        subir("HISTORIA_ANTERIOR", "anterior.png", MediaType.IMAGE_PNG_VALUE, PDF)
                .andExpect(status().isCreated());

        mockMvc.perform(get(ruta()).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void descargaElContenidoSubido() throws Exception {
        long idDocumento = idDelDocumentoSubido();

        String disposicion = mockMvc.perform(get(ruta() + "/" + idDocumento + "/contenido")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(PDF))
                .andReturn()
                .getResponse()
                .getHeader(HttpHeaders.CONTENT_DISPOSITION);

        // Se descarga como adjunto y conservando el nombre con el que se subio.
        assertThat(disposicion).contains("attachment").contains("informe.pdf");
    }

    @Test
    void rechazaUnFormatoNoAdmitido() throws Exception {
        subir("EXAMEN", "notas.txt", MediaType.TEXT_PLAIN_VALUE, PDF)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("documento_invalido"));
    }

    @Test
    void rechazaUnArchivoVacio() throws Exception {
        subir("EXAMEN", "vacio.pdf", MediaType.APPLICATION_PDF_VALUE, new byte[0])
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("documento_invalido"));
    }

    @Test
    void eliminaElDocumentoYLoDejaRegistradoEnLaAuditoria() throws Exception {
        long idDocumento = idDelDocumentoSubido();

        mockMvc.perform(delete(ruta() + "/" + idDocumento)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(ruta()).header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        List<RegistroAuditoria> registros =
                auditoria.findByTipoRecursoAndIdRecursoOrderByOcurridoEnDescIdDesc(
                        "DOCUMENTO_CLINICO", idDocumento);
        assertThat(registros).hasSize(1);
        assertThat(registros.getFirst().getAccion()).isEqualTo("DOCUMENTO_CLINICO_ELIMINADO");
        assertThat(registros.getFirst().getIdentificadorAcceso()).isEqualTo(RECEPCION_AMERICA);
        assertThat(registros.getFirst().getDetalle()).contains("informe.pdf");
    }

    @Test
    void noDevuelveElDocumentoDeOtroPaciente() throws Exception {
        long idDocumento = idDelDocumentoSubido();
        long otroPaciente = idDelPacienteCreado();

        mockMvc.perform(get("/api/pacientes/" + otroPaciente
                        + "/historia-clinica/documentos/" + idDocumento + "/contenido")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("documento_no_encontrado"));
    }

    @Test
    void devuelveNoEncontradoCuandoElPacienteNoExiste() throws Exception {
        mockMvc.perform(get("/api/pacientes/9999999/historia-clinica/documentos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    @Test
    void exigeAutenticacion() throws Exception {
        mockMvc.perform(get(ruta()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"));
    }

    private String ruta() {
        return "/api/pacientes/" + idPaciente + "/historia-clinica/documentos";
    }

    private ResultActions subir(String tipo, String nombre, String tipoContenido, byte[] contenido)
            throws Exception {
        MockMultipartFile archivo =
                new MockMultipartFile("archivo", nombre, tipoContenido, contenido);
        return mockMvc.perform(multipart(ruta())
                .file(archivo)
                .param("tipo", tipo)
                .header(HttpHeaders.AUTHORIZATION, autorizacion));
    }

    private long idDelDocumentoSubido() throws Exception {
        String cuerpo = subir("EXAMEN", "informe.pdf", MediaType.APPLICATION_PDF_VALUE, PDF)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(primerId(cuerpo));
    }

    private long idDelPacienteCreado() throws Exception {
        String cuerpo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return Long.parseLong(primerId(cuerpo));
    }

    /**
     * El identificador del recurso es el primer campo de la respuesta; el
     * paciente y la sede traen otros "id" mas adelante, de ahi el anclaje al
     * principio del cuerpo.
     */
    private static String primerId(String cuerpo) {
        return cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1");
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
