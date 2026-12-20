package com.caminando.historiaclinica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoria;
import com.caminando.audit.RegistroAuditoriaRepository;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Antecedentes y evaluacion inicial de la historia clinica de extremo a
 * extremo (Fase 2, ADR-097; RF-24, CU-18): listas fijas, texto libre, quien
 * lo modifico, ficha unica por historia, roles y catalogo.
 *
 * <p>Usa las sedes y los catalogos reales sembrados por las migraciones. La
 * clase es transaccional, de modo que lo que crea se deshace al terminar
 * cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class AntecedentesIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION = "recepcion.antecedentes";
    private static final String CAJA = "caja.antecedentes";
    private static final String ESPECIALISTA = "especialista.antecedentes";
    private static final String ESPECIALISTA_SIN_PERFIL = "sin.perfil.antecedentes";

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
    private RegistroAuditoriaRepository auditoria;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow(
                () -> new IllegalStateException("Falta la sede AM sembrada por V3."));
        idAmerica = america.getId();

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.setApellidos("Vargas");
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario caja = new Usuario(CAJA, passwordEncoder.encode(CONTRASENA), true);
        caja.getRoles().add(roles.findByNombre(RolSistema.CAJA.nombre()).orElseThrow());
        usuarios.save(caja);

        Usuario cuentaEspecialista = new Usuario(ESPECIALISTA, passwordEncoder.encode(CONTRASENA), true);
        cuentaEspecialista.setNombres("Luis");
        cuentaEspecialista.setApellidos("Mendoza");
        cuentaEspecialista.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaEspecialista);
        Especialista especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialistas.save(especialista);

        // Rol Especialista sin perfil: creada desde Usuarios, no desde Especialistas (ADR-094).
        Usuario sinPerfil = new Usuario(ESPECIALISTA_SIN_PERFIL, passwordEncoder.encode(CONTRASENA), true);
        sinPerfil.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        // Con la sede, ve al paciente (ADR-127) y lo que la frena es no tener perfil.
        sinPerfil.getSedes().add(america);
        usuarios.save(sinPerfil);
    }

    // --- Antecedentes ---

    @Test
    void laHistoriaNaceConAntecedentesVaciosYSinEvaluacion() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antecedentes.condiciones").isEmpty())
                .andExpect(jsonPath("$.antecedentes.alergias").isEmpty())
                .andExpect(jsonPath("$.antecedentes.modificadoEn").doesNotExist())
                .andExpect(jsonPath("$.evaluacionPodologica").doesNotExist());
    }

    @Test
    void recepcionActualizaLosAntecedentesYQuedaRegistradoQuienYCuando() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);

        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigosCondiciones\": [\"HIPERTENSION\", \"DIABETES\"],"
                                + " \"codigosAlergias\": [\"LATEX\"], \"alergiaOtra\": \" Mariscos \","
                                + " \"medicacionActual\": \"Metformina 850 mg\", \"observaciones\": \"  \"}"))
                .andExpect(status().isOk())
                // En el orden del catalogo, no en el que llegaron.
                .andExpect(jsonPath("$.condiciones[0].codigo").value("DIABETES"))
                .andExpect(jsonPath("$.condiciones[1].nombre").value("Hipertensión"))
                .andExpect(jsonPath("$.alergias[0].codigo").value("LATEX"))
                .andExpect(jsonPath("$.alergiaOtra").value("Mariscos"))
                .andExpect(jsonPath("$.medicacionActual").value("Metformina 850 mg"))
                .andExpect(jsonPath("$.observaciones").doesNotExist())
                .andExpect(jsonPath("$.modificadoEn").isNotEmpty())
                .andExpect(jsonPath("$.modificadoPor").value("Rocío Vargas"));

        // La consulta de la historia los trae, y la auditoria dejo constancia (RF-22).
        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antecedentes.condiciones.length()").value(2))
                .andExpect(jsonPath("$.antecedentes.modificadoPor").value("Rocío Vargas"));
        assertThat(auditoria.findAll())
                .extracting(RegistroAuditoria::getAccion)
                .contains("ANTECEDENTES_ACTUALIZADOS");
    }

    @Test
    void actualizarReemplazaElBloqueEntero() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);
        actualizarAntecedentes(idPaciente, recepcion, "{\"codigosCondiciones\": [\"DIABETES\"], \"medicacionActual\": \"x\"}");

        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigosAlergias\": [\"YODO\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.condiciones").isEmpty())
                .andExpect(jsonPath("$.medicacionActual").doesNotExist())
                .andExpect(jsonPath("$.alergias[0].codigo").value("YODO"));
    }

    /** Peso en kilos y estatura en metros, un valor actual de cada uno (ADR-126). */
    @Test
    void elPesoYLaEstaturaSeGuardanConLosAntecedentesYSeBorranSiNoVienen() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);

        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"peso\": 65.5, \"estatura\": 1.62}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").value(65.5))
                .andExpect(jsonPath("$.estatura").value(1.62));

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antecedentes.peso").value(65.5))
                .andExpect(jsonPath("$.antecedentes.estatura").value(1.62));

        // El bloque se reemplaza entero: sin peso ni estatura, quedan sin registrar.
        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigosCondiciones\": [\"DIABETES\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").doesNotExist())
                .andExpect(jsonPath("$.estatura").doesNotExist());
    }

    @Test
    void unPesoOUnaEstaturaFueraDeRangoOConMasDecimalesSeRechazan() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);

        for (String cuerpo : new String[] {
            "{\"peso\": 1.9}", "{\"peso\": 250.1}", "{\"peso\": 65.55}",
            "{\"estatura\": 0.39}", "{\"estatura\": 2.31}", "{\"estatura\": 1.625}",
            // En centimetros por error: 162 no es una estatura en metros.
            "{\"estatura\": 162}"
        }) {
            mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                            .header(HttpHeaders.AUTHORIZATION, recepcion)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
        }

        // Los extremos del rango si valen.
        actualizarAntecedentes(idPaciente, recepcion, "{\"peso\": 2, \"estatura\": 0.40}");
        actualizarAntecedentes(idPaciente, recepcion, "{\"peso\": 250.0, \"estatura\": 2.30}");
    }

    @Test
    void unCodigoFueraDeLaListaFijaSeRechaza() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);

        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigosCondiciones\": [\"GRIPE\"]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("condicion_clinica_no_encontrada"));

        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigosAlergias\": [\"POLEN\"]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("tipo_alergia_no_encontrado"));
    }

    /** Caja no entra a la historia clinica, ni a consultarla ni a editarla (RF-21, ADR-117). */
    @Test
    void cajaNoConsultaNiEditaLosAntecedentes() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));
        String caja = autorizacion(CAJA);

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
    }

    // --- Evaluacion inicial ---

    @Test
    void elEspecialistaAbreLaEvaluacionYLuegoLaReemplazaSobreLaMismaFicha() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));
        String especialista = autorizacion(ESPECIALISTA);

        String primera = mockMvc.perform(put(ruta(idPaciente) + "/evaluacion-podologica")
                        .header(HttpHeaders.AUTHORIZATION, especialista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"2026-09-02\", \"motivoConsulta\": \"Dolor en el talón\","
                                + " \"derecho\": {\"tipoPie\": \"PLANO\", \"alteraciones\": [\"HALLUX_VALGUS\", \"ONICOMICOSIS\"],"
                                + " \"pulsos\": \"PRESENTES\", \"sensibilidad\": \"NORMAL\"},"
                                + " \"riesgoPieDiabetico\": \"BAJO\", \"planInicial\": \"Plantillas\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").value("2026-09-02"))
                .andExpect(jsonPath("$.especialista.nombre").value("Luis Mendoza"))
                .andExpect(jsonPath("$.derecho.tipoPie").value("PLANO"))
                .andExpect(jsonPath("$.derecho.alteraciones.length()").value(2))
                .andExpect(jsonPath("$.izquierdo.tipoPie").doesNotExist())
                .andExpect(jsonPath("$.izquierdo.alteraciones").isEmpty())
                .andExpect(jsonPath("$.riesgoPieDiabetico").value("BAJO"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long idFicha = Long.parseLong(primera.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));

        // Segunda vez: misma ficha (mismo id), contenido reemplazado, riesgo cae a "no aplica".
        mockMvc.perform(put(ruta(idPaciente) + "/evaluacion-podologica")
                        .header(HttpHeaders.AUTHORIZATION, especialista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"2026-09-03\", \"izquierdo\": {\"alteraciones\": [\"VERRUGAS\"]}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idFicha))
                .andExpect(jsonPath("$.fecha").value("2026-09-03"))
                .andExpect(jsonPath("$.derecho.alteraciones").isEmpty())
                .andExpect(jsonPath("$.izquierdo.alteraciones[0]").value("VERRUGAS"))
                .andExpect(jsonPath("$.riesgoPieDiabetico").value("NO_APLICA"))
                .andExpect(jsonPath("$.motivoConsulta").doesNotExist());

        mockMvc.perform(get(ruta(idPaciente)).header(HttpHeaders.AUTHORIZATION, especialista))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluacionPodologica.id").value(idFicha));
        assertThat(auditoria.findAll())
                .extracting(RegistroAuditoria::getAccion)
                .contains("EVALUACION_PODOLOGICA_GUARDADA");
    }

    @Test
    void laEvaluacionExigeLaFecha() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));

        mockMvc.perform(put(ruta(idPaciente) + "/evaluacion-podologica")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivoConsulta\": \"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("fecha: es obligatoria"));
    }

    @Test
    void recepcionNoFirmaEvaluaciones() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idPaciente = idDelPacienteCreado(recepcion);

        mockMvc.perform(put(ruta(idPaciente) + "/evaluacion-podologica")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"2026-09-02\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaCuentaConRolEspecialistaPeroSinPerfilNoPuedeFirmar() throws Exception {
        long idPaciente = idDelPacienteCreado(autorizacion(RECEPCION));

        mockMvc.perform(put(ruta(idPaciente) + "/evaluacion-podologica")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ESPECIALISTA_SIN_PERFIL))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"2026-09-02\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("usuario_sin_perfil_especialista"));
    }

    // --- Catalogo ---

    @Test
    void elCatalogoTraeLasListasFijasConSusEtiquetas() throws Exception {
        mockMvc.perform(get("/api/historias-clinicas/catalogo").header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.condiciones[0].codigo").value("DIABETES"))
                .andExpect(jsonPath("$.condiciones.length()").value(9))
                .andExpect(jsonPath("$.alergias.length()").value(5))
                .andExpect(jsonPath("$.tiposDePie[?(@.codigo == 'CAVO')].nombre").value("Cavo"))
                .andExpect(jsonPath("$.alteraciones.length()").value(7))
                .andExpect(jsonPath("$.riesgosPieDiabetico[0].codigo").value("NO_APLICA"))
                .andExpect(jsonPath("$.estadosPulsos.length()").value(3))
                .andExpect(jsonPath("$.sensibilidades.length()").value(3));
    }

    // --- Utilidades ---

    private static String ruta(long idPaciente) {
        return "/api/pacientes/" + idPaciente + "/historia-clinica";
    }

    private void actualizarAntecedentes(long idPaciente, String autorizacion, String cuerpo) throws Exception {
        mockMvc.perform(put(ruta(idPaciente) + "/antecedentes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk());
    }

    private long idDelPacienteCreado(String autorizacion) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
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
