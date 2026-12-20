package com.caminando.paciente;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoria;
import com.caminando.audit.RegistroAuditoriaRepository;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * API de pacientes de extremo a extremo: generacion del codigo, alcance por
 * sede, edicion, validacion de los datos personales y errores (ADR-065 a
 * ADR-069, ADR-072 y ADR-073).
 *
 * <p>Usa las sedes reales sembradas por {@code V3__sedes_iniciales.sql}
 * (ADR-070). La clase es transaccional, de modo que los correlativos que
 * consume se deshacen al terminar cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class PacienteIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String RECEPCION_AMERICA = "recepcion.america.pacientes";
    private static final String ADMINISTRADOR = "administrador.pacientes";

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

    @Autowired
    private JdbcTemplate jdbc;

    @PersistenceContext
    private EntityManager entityManager;

    private Long idAmerica;
    private Long idKids;
    private Long idLarco;
    private Long idEspecialista;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedePorCodigo("AM");
        Sede kids = sedePorCodigo("KI");
        Sede larco = sedePorCodigo("LA");
        idAmerica = america.getId();
        idKids = kids.getId();
        idLarco = larco.getId();

        // Recepcion trabaja solo en America (RB-04).
        Usuario recepcion =
                new Usuario(RECEPCION_AMERICA, passwordEncoder.encode(CONTRASENA), true);
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        // Administrador sin filas en usuario_sede (ADR-055).
        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        Usuario cuentaEspecialista = new Usuario("especialista.pacientes", passwordEncoder.encode(CONTRASENA), true);
        cuentaEspecialista.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuentaEspecialista);
        Especialista especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialistas.save(especialista);
        idEspecialista = especialista.getId();
    }

    private Sede sedePorCodigo(String codigo) {
        return sedes.findByCodigo(codigo).orElseThrow(
                () -> new IllegalStateException("Falta la sede " + codigo + " sembrada por V3."));
    }

    // --- Alta y generacion del codigo (ADR-065) ---

    @Test
    void registraElPacienteYGeneraElCodigoDeSuSede() throws Exception {
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaCompleta(idAmerica)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.codigo").value("AM-000001"))
                .andExpect(jsonPath("$.sedeRegistro.codigo").value("AM"))
                .andExpect(jsonPath("$.nombres").value("Ana"))
                .andExpect(jsonPath("$.apellidos").value("Quispe"))
                .andExpect(jsonPath("$.dni").value("40404040"))
                .andExpect(jsonPath("$.fechaNacimiento").value("1990-01-01"));
    }

    @Test
    void elCorrelativoEsIndependientePorSede() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);

        crear(administrador, idAmerica, "AM-000001");
        crear(administrador, idAmerica, "AM-000002");
        crear(administrador, idKids, "KI-000001");
    }

    @Test
    void elAltaAdmiteSoloLaSedeDeRegistro() throws Exception {
        // Los datos personales son opcionales (ADR-068).
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("AM-000001"))
                .andExpect(jsonPath("$.nombres").doesNotExist());
    }

    @Test
    void elAltaExigeLaSedeDeRegistro() throws Exception {
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("idSedeRegistro: es obligatoria"));
    }

    @Test
    void elAltaRechazaUnaSedeInexistente() throws Exception {
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": 999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("sede_no_encontrada"));
    }

    // --- Alcance por sede y por grupo de pacientes (ADR-066, ADR-127) ---

    @Test
    void permiteRegistrarEnLaSedeAutorizada() throws Exception {
        crear(autorizacion(RECEPCION_AMERICA), idAmerica, "AM-000001");
    }

    @Test
    void rechazaRegistrarEnUnaSedeNoAutorizada() throws Exception {
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idKids + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void elAdministradorRegistraEnCualquierSede() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);

        crear(administrador, idAmerica, "AM-000001");
        crear(administrador, idKids, "KI-000001");
        crear(administrador, idLarco, "LA-000001");
    }

    @Test
    void laBusquedaTraePacientesDeSuGrupoYNoLosDeOtro() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        crear(administrador, idKids, "KI-000001");
        crear(administrador, idLarco, "LA-000001");
        String recepcion = autorizacion(RECEPCION_AMERICA);

        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", "KI-000001")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].sedeRegistro.codigo").value("KI"));
        // Larco no comparte pacientes con America (ADR-127): tampoco por la busqueda ordenada.
        for (String orden : new String[] {null, "asc"}) {
            var peticion = get("/api/pacientes")
                    .param("busqueda", "LA-000001")
                    .header(HttpHeaders.AUTHORIZATION, recepcion);
            if (orden != null) {
                peticion.param("ordenUltimaCita", orden);
            }
            mockMvc.perform(peticion)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElementos").value(0));
        }
    }

    @Test
    void consultaUnPacienteDeOtraSedeDeSuGrupo() throws Exception {
        long id = idDelCreado(autorizacion(ADMINISTRADOR), idKids);

        // America y Kids comparten pacientes (ADR-127).
        mockMvc.perform(get("/api/pacientes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("KI-000001"))
                .andExpect(jsonPath("$.sedeRegistro.codigo").value("KI"));
    }

    /** Un paciente de otro grupo no existe para quien no lo ve: 404, no 403 (ADR-127). */
    @Test
    void unPacienteDeLarcoNoExisteParaRecepcionDeAmerica() throws Exception {
        long id = idDelCreado(autorizacion(ADMINISTRADOR), idLarco);
        String recepcion = autorizacion(RECEPCION_AMERICA);

        mockMvc.perform(get("/api/pacientes/" + id).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
        mockMvc.perform(put("/api/pacientes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    // --- Busqueda (ADR-069) ---

    @Test
    void buscaPorDniNombresApellidosTelefonoYCelular() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaCompleta(idAmerica)))
                .andExpect(status().isCreated());

        // Los telefonos se buscan por fragmento, como el resto (reunion del 2026-09-04).
        for (String termino : new String[] {"40404040", "ana", "QUISPE", "am-0000", "999111222", "1112", "044111"}) {
            mockMvc.perform(get("/api/pacientes")
                            .param("busqueda", termino)
                            .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.contenido[0].codigo").value("AM-000001"));
        }
    }

    /** Pedido del 2026-12-14: el codigo de archivo nuevo («Q-1») tambien se busca, en el listado y el orden por ultima cita. */
    @Test
    void elCodigoDeArchivoNuevoSeBusca() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        String codigoArchivo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaCompleta(idAmerica)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()
                .replaceAll("(?s).*?\"codigoArchivo\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", codigoArchivo.toLowerCase())
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].codigoArchivo").value(codigoArchivo));
        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", codigoArchivo)
                        .param("ordenUltimaCita", "desc")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    /** Lo pone la migracion (2026-12-12): se ve en la ficha y el listado, y se busca por el. */
    @Test
    void elCodigoDeArchivoDelSistemaAnteriorSeVeYSeBusca() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaCompleta(idAmerica)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivoAnterior").doesNotExist());
        entityManager.flush();
        jdbc.update("update paciente set codigo_archivo_anterior = 'M-592 (América)' where codigo = 'AM-000001'");
        // La columna es de solo lectura para JPA: el paciente ya cargado no la ve sin esto.
        entityManager.clear();

        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", "m-592")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].codigo").value("AM-000001"))
                .andExpect(jsonPath("$.contenido[0].codigoArchivoAnterior").value("M-592 (América)"));

        String id = mockMvc.perform(get("/api/pacientes").param("busqueda", "AM-000001")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andReturn().getResponse().getContentAsString()
                .replaceAll("(?s).*?\"id\"\\s*:\\s*(\\d+).*", "$1");
        mockMvc.perform(get("/api/pacientes/" + id).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoArchivoAnterior").value("M-592 (América)"));
    }

    @Test
    void laBusquedaSinTextoDevuelveElListadoPaginado() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        crear(administrador, idAmerica, "AM-000001");
        crear(administrador, idKids, "KI-000001");

        mockMvc.perform(get("/api/pacientes")
                        .param("tamano", "1")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.contenido.length()").value(1))
                .andExpect(jsonPath("$.contenido[0].codigo").value("AM-000001"));
    }

    @Test
    void elFiltroPorSedeDeRegistroAcotaDentroDeLosGruposQueSeVen() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        crear(administrador, idAmerica, "AM-000001");
        crear(administrador, idKids, "KI-000001");
        crear(administrador, idLarco, "LA-000001");

        // Recepcion de America filtra por Kids, que es de su grupo (ADR-127).
        mockMvc.perform(get("/api/pacientes")
                        .param("idSedeRegistro", String.valueOf(idKids))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].codigo").value("KI-000001"));

        // Se combina con el texto y con el orden por ultima cita.
        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", "0001")
                        .param("idSedeRegistro", String.valueOf(idLarco))
                        .param("ordenUltimaCita", "desc")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].codigo").value("LA-000001"));

        // Filtrar por Larco no le abre el otro grupo.
        mockMvc.perform(get("/api/pacientes")
                        .param("idSedeRegistro", String.valueOf(idLarco))
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));

        // Sin el parametro ve su grupo, America y Kids; el Administrador, todo.
        mockMvc.perform(get("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_AMERICA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));
        mockMvc.perform(get("/api/pacientes").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3));
    }

    // --- Edicion (ADR-067) ---

    @Test
    void editaLosDatosPersonalesSinTocarElCodigoNiLaSede() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        long id = idDelCreado(token, idAmerica);

        mockMvc.perform(put("/api/pacientes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana María\", \"celular\": \"999888777\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombres").value("Ana María"))
                .andExpect(jsonPath("$.celular").value("999888777"))
                .andExpect(jsonPath("$.codigo").value("AM-000001"))
                .andExpect(jsonPath("$.sedeRegistro.id").value(idAmerica));
    }

    // --- Codigo de archivo, especialista preferido y marca de problematico (reunion del 2026-09-04) ---

    @Test
    void elCodigoDeArchivoSaleDeLaLetraDelApellidoYCorreParLetraYSede() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);

        alta(idAmerica, "\"apellidos\": \"Quiñones\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("Q-1"));
        alta(idAmerica, "\"apellidos\": \"quispe\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("Q-2"));
        // Otra letra en la misma sede y la misma letra en otra sede empiezan de uno.
        alta(idAmerica, "\"apellidos\": \"Ávila\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("A-1"));
        alta(idAmerica, "\"apellidos\": \"Ñahui\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("Ñ-1"));
        alta(idKids, "\"apellidos\": \"Quispe\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("Q-1"));
        // La CH es letra propia (pedido de la clinica del 2026-12-14), aparte de la C.
        alta(idAmerica, "\"apellidos\": \"Chávez\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("CH-1"));
        alta(idAmerica, "\"apellidos\": \"Castro\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("C-1"));
        alta(idAmerica, "\"apellidos\": \" chang\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("CH-2"));
        // La LL tambien, como en el sistema anterior (2026-12-15).
        alta(idAmerica, "\"apellidos\": \"Llanos\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("LL-1"));
        alta(idAmerica, "\"apellidos\": \"López\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoArchivo").value("L-1"));

        // El listado y las citas lo llevan en el resumen, para la tarjeta de la agenda.
        mockMvc.perform(get("/api/pacientes").param("busqueda", "Ñahui")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].codigoArchivo").value("Ñ-1"))
                .andExpect(jsonPath("$.contenido[0].problematico").value(false));
    }

    @Test
    void sinApellidosNoHayCodigoDeArchivoHastaQueLosTengaYDespuesNoCambia() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        long id = idDelCreado(token, idAmerica);

        mockMvc.perform(get("/api/pacientes/" + id).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoArchivo").doesNotExist());

        editar(token, id, "{\"apellidos\": \"Rojas\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoArchivo").value("R-1"));

        // Corregir el apellido no toca la etiqueta del folder.
        editar(token, id, "{\"apellidos\": \"Torres\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apellidos").value("Torres"))
                .andExpect(jsonPath("$.codigoArchivo").value("R-1"));
    }

    @Test
    void elEspecialistaPreferidoEsOpcionalSeGuardaYSeQuita() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);

        String cuerpo = alta(idAmerica, "\"idEspecialistaPreferido\": " + idEspecialista)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especialistaPreferido.id").value(idEspecialista))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));

        editar(token, id, "{\"idEspecialistaPreferido\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.especialistaPreferido").doesNotExist());

        editar(token, id, "{\"idEspecialistaPreferido\": 999999}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("especialista_no_encontrado"));
    }

    @Test
    void soloAdministracionMarcaAlPacienteProblematicoYTodosLoVen() throws Exception {
        String recepcion = autorizacion(RECEPCION_AMERICA);
        String administrador = autorizacion(ADMINISTRADOR);
        long id = idDelCreado(recepcion, idAmerica);

        mockMvc.perform(put("/api/pacientes/" + id + "/problematico")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problematico\": true, \"motivo\": \"No paga\"}"))
                .andExpect(status().isForbidden());

        // Con la marca, el motivo es obligatorio.
        mockMvc.perform(put("/api/pacientes/" + id + "/problematico")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problematico\": true, \"motivo\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("motivo_problematico_obligatorio"));

        mockMvc.perform(put("/api/pacientes/" + id + "/problematico")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problematico\": true, \"motivo\": \"Faltó tres veces sin avisar\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problematico").value(true))
                .andExpect(jsonPath("$.motivoProblematico").value("Faltó tres veces sin avisar"));

        // Recepcion la ve, con el motivo.
        mockMvc.perform(get("/api/pacientes/" + id).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problematico").value(true))
                .andExpect(jsonPath("$.motivoProblematico").value("Faltó tres veces sin avisar"));

        // Quitarla limpia el motivo; y queda auditado quien la puso y quien la quito.
        mockMvc.perform(put("/api/pacientes/" + id + "/problematico")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"problematico\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problematico").value(false))
                .andExpect(jsonPath("$.motivoProblematico").doesNotExist());
        assertThat(auditoria.findAll())
                .filteredOn(registro -> "PACIENTE".equals(registro.getTipoRecurso()) && registro.getIdRecurso() == id)
                .extracting(RegistroAuditoria::getAccion)
                .containsExactly("PACIENTE_MARCADO_PROBLEMATICO", "PACIENTE_MARCA_PROBLEMATICO_RETIRADA");
    }

    @Test
    void laEdicionIgnoraElCodigoYLaSedeQueLleguenEnElCuerpo() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        long id = idDelCreado(token, idAmerica);

        mockMvc.perform(put("/api/pacientes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\", \"codigo\": \"XX-999999\", \"sedeRegistro\": {\"id\": "
                                + idKids + "}, \"idSedeRegistro\": " + idKids + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("AM-000001"))
                .andExpect(jsonPath("$.sedeRegistro.id").value(idAmerica));

        mockMvc.perform(get("/api/pacientes/" + id).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.codigo").value("AM-000001"))
                .andExpect(jsonPath("$.sedeRegistro.id").value(idAmerica));
    }

    // --- Sedes disponibles para el formulario (ADR-071) ---

    @Test
    void listaLasSedesSembradasParaElFormulario() throws Exception {
        mockMvc.perform(get("/api/sedes").header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo == 'AM')].nombre").value("América"))
                .andExpect(jsonPath("$[?(@.codigo == 'KI')].nombre").value("Kids"))
                .andExpect(jsonPath("$[?(@.codigo == 'LA')].nombre").value("Larco"));
    }

    @Test
    void sinAutenticacionNoSePuedenListarLasSedes() throws Exception {
        mockMvc.perform(get("/api/sedes")).andExpect(status().isUnauthorized());
    }

    // --- Errores ---

    @Test
    void elPacienteInexistenteDevuelve404() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);

        mockMvc.perform(get("/api/pacientes/999999").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"))
                .andExpect(jsonPath("$.ruta").value("/api/pacientes/999999"));

        mockMvc.perform(put("/api/pacientes/999999")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));
    }

    @Test
    void sinAutenticacionLaApiDePacientesResponde401() throws Exception {
        mockMvc.perform(get("/api/pacientes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("no_autenticado"));

        mockMvc.perform(get("/api/pacientes/1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/pacientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/pacientes/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\"}"))
                .andExpect(status().isUnauthorized());
    }

    // --- Formato de los datos personales (ADR-072) ---

    @Test
    void rechazaElDniQueNoTieneOchoDigitos() throws Exception {
        for (String dni : new String[] {"1234", "404040401", "4040404a"}) {
            alta(idAmerica, "\"dni\": \"" + dni + "\"")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                    .andExpect(jsonPath("$.detalles[0]").value("dni: debe tener 8 dígitos"));
        }
    }

    @Test
    void rechazaElTelefonoQueNoSonSeisADoceDigitos() throws Exception {
        for (String telefono : new String[] {"12345", "1234567890123", "044-111222"}) {
            alta(idAmerica, "\"telefono\": \"" + telefono + "\"")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detalles[0]").value("telefono: debe tener entre 6 y 12 dígitos"));
        }
    }

    @Test
    void rechazaElCelularQueNoEsDeNueveDigitosEmpezandoPorNueve() throws Exception {
        for (String celular : new String[] {"899111222", "99911122", "9991112223", "+0123456789", "+1234567"}) {
            alta(idAmerica, "\"celular\": \"" + celular + "\"")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detalles[0]")
                            .value("celular: debe tener 9 dígitos y empezar por 9, o si es extranjero empezar por + y el código de país"));
        }
    }

    @Test
    void aceptaUnCelularExtranjeroConSuCodigoDePais() throws Exception {
        // Pedido de la clinica del 2026-12-14: pacientes con numero de otro pais.
        alta(idAmerica, "\"celular\": \"+54 9 11 2345-6789\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.celular").value("+5491123456789"));
    }

    @Test
    void rechazaElEmailMalFormado() throws Exception {
        alta(idAmerica, "\"email\": \"ana@\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("email: no tiene un formato válido"));
    }

    @Test
    void rechazaLaFechaDeNacimientoFutura() throws Exception {
        String manana = LocalDate.now().plusDays(1).toString();

        alta(idAmerica, "\"fechaNacimiento\": \"" + manana + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]")
                        .value("fechaNacimiento: no puede ser posterior a hoy"));
    }

    @Test
    void rechazaLosTextosQueSuperanSuLongitudMaxima() throws Exception {
        alta(idAmerica, "\"nombres\": \"" + "a".repeat(101) + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("nombres: supera los 100 caracteres"));

        alta(idAmerica, "\"domicilio\": \"" + "a".repeat(201) + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("domicilio: supera los 200 caracteres"));
    }

    @Test
    void informaTodosLosCamposInvalidosDeUnaVez() throws Exception {
        alta(idAmerica, "\"dni\": \"123\", \"email\": \"ana@\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.length()").value(2))
                .andExpect(jsonPath("$.detalles[0]").value("dni: debe tener 8 dígitos"))
                .andExpect(jsonPath("$.detalles[1]").value("email: no tiene un formato válido"));
    }

    @Test
    void losCamposEnBlancoEquivalenAOmitirlos() throws Exception {
        // Un campo opcional que el usuario deja vacio no debe fallar por formato.
        alta(idAmerica, "\"dni\": \"\", \"celular\": \"   \", \"email\": \"\", \"nombres\": \" \"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dni").doesNotExist())
                .andExpect(jsonPath("$.celular").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.nombres").doesNotExist());
    }

    @Test
    void guardaLosTextosRecortados() throws Exception {
        alta(idAmerica, "\"nombres\": \"  Ana  \", \"dni\": \" 40404040 \"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombres").value("Ana"))
                .andExpect(jsonPath("$.dni").value("40404040"));
    }

    @Test
    void laEdicionAplicaLasMismasValidaciones() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        long id = idDelCreado(token, idAmerica);

        mockMvc.perform(put("/api/pacientes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dni\": \"123\", \"celular\": \"111222333\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"))
                .andExpect(jsonPath("$.detalles[0]").value("celular: debe tener 9 dígitos y empezar por 9, o si es extranjero empezar por + y el código de país"))
                .andExpect(jsonPath("$.detalles[1]").value("dni: debe tener 8 dígitos"));
    }

    // --- Unicidad del DNI (ADR-073) ---

    @Test
    void rechazaUnDniYaRegistrado() throws Exception {
        String token = autorizacion(ADMINISTRADOR);
        alta(idAmerica, "\"dni\": \"40404040\"").andExpect(status().isCreated());

        // Tambien desde otra sede: el DNI es unico en todo el sistema.
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idKids + ", \"dni\": \"40404040\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dni_duplicado"))
                .andExpect(jsonPath("$.mensaje").value("Ya existe un paciente con el DNI 40404040."));
    }

    // --- Carnet de extranjeria (decision del 2026-12-10) ---

    @Test
    void registraUnPacienteConCarnetDeExtranjeria() throws Exception {
        alta(idAmerica, "\"tipoDocumento\": \"CARNET_EXTRANJERIA\", \"dni\": \" 00123456a \"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoDocumento").value("CARNET_EXTRANJERIA"))
                .andExpect(jsonPath("$.dni").value("00123456A"));
    }

    @Test
    void sinTipoElDocumentoEsDni() throws Exception {
        alta(idAmerica, "\"dni\": \"40404040\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoDocumento").value("DNI"));
    }

    @Test
    void rechazaElCarnetConFormatoInvalido() throws Exception {
        for (String numero : new String[] {"12345678", "1234567890123", "00-12345"}) {
            alta(idAmerica, "\"tipoDocumento\": \"CARNET_EXTRANJERIA\", \"dni\": \"" + numero + "\"")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detalles[0]")
                            .value("dni: el carnet de extranjería debe tener de 9 a 12 letras o dígitos"));
        }
    }

    /**
     * La duplicidad es por tipo y numero: un carnet choca con otro carnet
     * igual en el grupo, nunca con un DNI.
     */
    @Test
    void rechazaUnCarnetYaRegistradoPeroNoLoConfundeConUnDni() throws Exception {
        String carnet = "\"tipoDocumento\": \"CARNET_EXTRANJERIA\", \"dni\": \"001234567\"";
        alta(idAmerica, carnet).andExpect(status().isCreated());
        alta(idAmerica, carnet)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dni_duplicado"))
                .andExpect(jsonPath("$.mensaje")
                        .value("Ya existe un paciente con el carnet de extranjería 001234567."));

        alta(idAmerica, "\"dni\": \"00123456\"").andExpect(status().isCreated());
    }

    @Test
    void variosPacientesPuedenQuedarseSinDni() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);

        crear(administrador, idAmerica, "AM-000001");
        crear(administrador, idAmerica, "AM-000002");
    }

    @Test
    void laEdicionConservaElDniDelPropioPaciente() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        long id = idDelCreado(token, idAmerica);

        editar(token, id, "{\"dni\": \"40404040\"}").andExpect(status().isOk());
        editar(token, id, "{\"dni\": \"40404040\", \"nombres\": \"Ana\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dni").value("40404040"))
                .andExpect(jsonPath("$.nombres").value("Ana"));
    }

    @Test
    void laEdicionRechazaElDniDeOtroPaciente() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        alta(idAmerica, "\"dni\": \"40404040\"").andExpect(status().isCreated());
        long id = idDelCreado(token, idAmerica);

        editar(token, id, "{\"dni\": \"40404040\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dni_duplicado"));
    }

    @Test
    void permiteLiberarElDniYReasignarlo() throws Exception {
        String token = autorizacion(RECEPCION_AMERICA);
        long primero = idDelCreado(token, idAmerica);
        long segundo = idDelCreado(token, idAmerica);

        editar(token, primero, "{\"dni\": \"40404040\"}").andExpect(status().isOk());
        editar(token, primero, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.dni").doesNotExist());
        editar(token, segundo, "{\"dni\": \"40404040\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dni").value("40404040"));
    }

    // --- Ultima cita y su orden (RB-18, ADR-033, ADR-092 paso 6) ---

    @Test
    void elListadoPorDefectoTraeLaUltimaCitaDeCadaPaciente() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long conCita = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, conCita, "2031-03-01T21:00:00Z");
        idDelCreado(administrador, idAmerica);

        mockMvc.perform(get("/api/pacientes").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].codigo").value("AM-000001"))
                .andExpect(jsonPath("$.contenido[0].ultimaCita").value("2031-03-01T21:00:00Z"))
                .andExpect(jsonPath("$.contenido[1].codigo").value("AM-000002"))
                .andExpect(jsonPath("$.contenido[1].ultimaCita").doesNotExist());
    }

    @Test
    void ordenaAscendentePorUltimaCitaConLosPacientesSinCitaAlFinal() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long reciente = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, reciente, "2031-06-01T21:00:00Z");
        long antiguo = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, antiguo, "2031-01-01T21:00:00Z");
        long sinCita = idDelCreado(administrador, idAmerica);

        mockMvc.perform(get("/api/pacientes")
                        .param("ordenUltimaCita", "asc")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].id").value(antiguo))
                .andExpect(jsonPath("$.contenido[1].id").value(reciente))
                .andExpect(jsonPath("$.contenido[2].id").value(sinCita))
                .andExpect(jsonPath("$.contenido[2].ultimaCita").doesNotExist());
    }

    @Test
    void ordenaDescendentePorUltimaCitaConLosPacientesSinCitaAlFinalIgual() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long reciente = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, reciente, "2031-06-01T21:00:00Z");
        long antiguo = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, antiguo, "2031-01-01T21:00:00Z");
        long sinCita = idDelCreado(administrador, idAmerica);

        mockMvc.perform(get("/api/pacientes")
                        .param("ordenUltimaCita", "desc")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].id").value(reciente))
                .andExpect(jsonPath("$.contenido[1].id").value(antiguo))
                .andExpect(jsonPath("$.contenido[2].id").value(sinCita));
    }

    @Test
    void combinaBusquedaConElOrdenPorUltimaCita() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long conDniAntiguo = idDelCreado(administrador, idAmerica);
        editar(administrador, conDniAntiguo, "{\"dni\": \"70000001\"}").andExpect(status().isOk());
        idDeLaCitaCreada(administrador, conDniAntiguo, "2031-01-01T21:00:00Z");

        long conDniReciente = idDelCreado(administrador, idAmerica);
        editar(administrador, conDniReciente, "{\"dni\": \"70000002\"}").andExpect(status().isOk());
        idDeLaCitaCreada(administrador, conDniReciente, "2031-06-01T21:00:00Z");

        // Otro paciente que no coincide con la busqueda, no debe aparecer.
        idDelCreado(administrador, idAmerica);

        mockMvc.perform(get("/api/pacientes")
                        .param("busqueda", "7000000")
                        .param("ordenUltimaCita", "desc")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.contenido[0].id").value(conDniReciente))
                .andExpect(jsonPath("$.contenido[1].id").value(conDniAntiguo));
    }

    @Test
    void unOrdenUltimaCitaInvalidoCaeAlOrdenPorDefectoSinError() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        crear(administrador, idAmerica, "AM-000001");

        mockMvc.perform(get("/api/pacientes")
                        .param("ordenUltimaCita", "xyz")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].codigo").value("AM-000001"));
    }

    @Test
    void laPaginacionConOrdenPorUltimaCitaNoRepiteNiSaltaPacientes() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long primero = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, primero, "2031-01-01T21:00:00Z");
        long segundo = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, segundo, "2031-02-01T21:00:00Z");
        long tercero = idDelCreado(administrador, idAmerica);
        idDeLaCitaCreada(administrador, tercero, "2031-03-01T21:00:00Z");

        mockMvc.perform(get("/api/pacientes")
                        .param("ordenUltimaCita", "asc")
                        .param("tamano", "2")
                        .param("pagina", "0")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.contenido[0].id").value(primero))
                .andExpect(jsonPath("$.contenido[1].id").value(segundo));

        mockMvc.perform(get("/api/pacientes")
                        .param("ordenUltimaCita", "asc")
                        .param("tamano", "2")
                        .param("pagina", "1")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(tercero));
    }

    private void idDeLaCitaCreada(String autorizacion, long idPaciente, String fechaHoraInicio) throws Exception {
        mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica
                                + ", \"idEspecialista\": " + idEspecialista
                                + ", \"idPaciente\": " + idPaciente
                                + ", \"fechaHoraInicio\": \"" + fechaHoraInicio + "\""
                                + ", \"duracionMinutos\": 30}"))
                .andExpect(status().isCreated());
    }

    // --- Utilidades ---

    /** Alta con la sede indicada y los datos personales que se quieran probar. */
    private ResultActions alta(Long idSede, String datosPersonales) throws Exception {
        return mockMvc.perform(post("/api/pacientes")
                .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idSedeRegistro\": " + idSede + ", " + datosPersonales + "}"));
    }

    private ResultActions editar(String autorizacion, long id, String cuerpo) throws Exception {
        return mockMvc.perform(put("/api/pacientes/" + id)
                .header(HttpHeaders.AUTHORIZATION, autorizacion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }


    private static String altaCompleta(Long idSede) {
        return "{\"idSedeRegistro\": " + idSede
                + ", \"nombres\": \"Ana\""
                + ", \"apellidos\": \"Quispe\""
                + ", \"dni\": \"40404040\""
                + ", \"domicilio\": \"Av. Siempre Viva 123\""
                + ", \"telefono\": \"044111222\""
                + ", \"celular\": \"999111222\""
                + ", \"email\": \"ana@example.com\""
                + ", \"fechaNacimiento\": \"1990-01-01\"}";
    }

    private void crear(String autorizacion, Long idSede, String codigoEsperado) throws Exception {
        mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idSede + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(codigoEsperado));
    }

    private long idDelCreado(String autorizacion, Long idSede) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idSede + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        // El id del paciente es el primer campo del detalle; sedeRegistro trae otro
        // "id" mas adelante, de ahi el anclaje al principio del cuerpo.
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
