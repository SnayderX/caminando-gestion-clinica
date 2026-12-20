package com.caminando.cita;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import com.caminando.security.RolSistema;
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
 * Pago de atenciones con descuento y anticipo de Biomecanica (RF-17
 * completo; decisiones del equipo del 2026-09-13, ADR-114): una cita se
 * cobra una vez por el importe de su atencion, con descuento opcional y
 * motivo; la de Biomecanica se cobra por adelantado y la atencion queda
 * cubierta; anular exige motivo y deja la cita cobrable; cancelar la cita no
 * toca el anticipo; Caja y otra sede no cobran.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class PagoCitaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.pago.cita";
    private static final String RECEPCION = "recepcion.pago.cita";
    private static final String RECEPCION_OTRA_SEDE = "recepcion.otra.pago.cita";
    private static final String CAJA = "caja.pago.cita";
    private static final String PODOLOGO = "podologo.pago.cita";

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
    private String codigoPaciente;
    private Long idQuiropodia;
    private Long idEstudioBiomecanico;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        Sede kids = sedes.findByCodigo("KI").orElseThrow();
        idAmerica = america.getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.setNombres("Admin");
        administrador.getRoles().add(rol(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(rol(RolSistema.RECEPCION));
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario recepcionOtra = new Usuario(RECEPCION_OTRA_SEDE, passwordEncoder.encode(CONTRASENA), true);
        recepcionOtra.setNombres("Elena");
        recepcionOtra.getRoles().add(rol(RolSistema.RECEPCION));
        recepcionOtra.getSedes().add(kids);
        usuarios.save(recepcionOtra);

        Usuario caja = new Usuario(CAJA, passwordEncoder.encode(CONTRASENA), true);
        caja.setNombres("Carla");
        caja.getRoles().add(rol(RolSistema.CAJA));
        caja.getSedes().add(america);
        usuarios.save(caja);

        Usuario cuenta = new Usuario(PODOLOGO, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(rol(RolSistema.ESPECIALISTA));
        usuarios.save(cuenta);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        podologo.getEspecialidades().add(especialidad("Podología"));
        podologo.getEspecialidades().add(especialidad("Biomecánica"));
        idPodologo = especialistas.save(podologo).getId();

        Procedimiento quiropodia = new Procedimiento("Quiropodia", especialidad("Podología"));
        quiropodia.setPrecioReferencia(new BigDecimal("60.00"));
        idQuiropodia = procedimientos.save(quiropodia).getId();
        Procedimiento estudio = new Procedimiento("Estudio biomecánico", especialidad("Biomecánica"));
        estudio.setPrecioReferencia(new BigDecimal("250.00"));
        idEstudioBiomecanico = procedimientos.save(estudio).getId();

        String paciente = mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Ana\", \"apellidos\": \"Quispe\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        idPaciente = idDe(paciente);
        // El primer "codigo" del cuerpo es el del paciente; la sede de registro viene despues.
        codigoPaciente = paciente.replaceAll("^.*?\"codigo\"\\s*:\\s*\"([^\"]+)\".*$", "$1");
    }

    @Test
    void seCobraLaAtencionUnaVezPorSuImporteYSeAnulaConMotivo() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        String administrador = autorizacion(ADMINISTRADOR);
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-06T14:00:00Z", null);

        // Sin atencion ni Biomecanica no hay nada que cobrar.
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estadoCobro").value("SIN_IMPORTE"))
                .andExpect(jsonPath("$.importeACobrar").doesNotExist())
                .andExpect(jsonPath("$.pago").doesNotExist());
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_sin_importe"));

        registrarAtencion(recepcion, idCita, idQuiropodia);
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estadoCobro").value("PENDIENTE_DE_COBRO"))
                .andExpect(jsonPath("$.importeACobrar").value(60.0));

        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"))
                .andExpect(jsonPath("$.pago.tipo").value("ATENCION"))
                .andExpect(jsonPath("$.pago.importeOriginal").value(60.0))
                .andExpect(jsonPath("$.pago.descuento").value(0))
                .andExpect(jsonPath("$.pago.motivoDescuento").doesNotExist())
                .andExpect(jsonPath("$.pago.monto").value(60.0))
                .andExpect(jsonPath("$.pago.metodo").value("YAPE"))
                .andExpect(jsonPath("$.pago.estado").value("REGISTRADO"))
                .andExpect(jsonPath("$.pago.registradoPor").value("Rocío"))
                .andExpect(jsonPath("$.pago.concepto").value("Atención · Cita " + idCita + " · " + codigoPaciente + " Ana Quispe"));

        // Una sola vez.
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("EFECTIVO", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_ya_pagada"));

        // El pago se ve en el listado de la agenda (tarjeta) y en la ficha del paciente.
        mockMvc.perform(get("/api/citas")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", "2031-05-06T12:00:00Z")
                        .param("hasta", "2031-05-07T12:00:00Z")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.contenido[0].pago.tipo").value("ATENCION"))
                .andExpect(jsonPath("$.contenido[0].pago.estado").value("REGISTRADO"))
                .andExpect(jsonPath("$.contenido[0].pago.monto").value(60.0));

        // Anular sin motivo no vale; con motivo, una sola vez, y la cita queda cobrable de nuevo.
        mockMvc.perform(put("/api/citas/" + idCita + "/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
        mockMvc.perform(put("/api/citas/" + idCita + "/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se cobró con el método equivocado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCobro").value("PAGO_ANULADO"))
                .andExpect(jsonPath("$.pago.estado").value("ANULADO"))
                .andExpect(jsonPath("$.pago.anuladoPor").value("Rocío"))
                .andExpect(jsonPath("$.pago.motivoAnulacion").value("Se cobró con el método equivocado"))
                .andExpect(jsonPath("$.importeACobrar").value(60.0));
        mockMvc.perform(put("/api/citas/" + idCita + "/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Otra vez\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("pago_ya_anulado"));

        // Nuevo cobro, ahora con descuento.
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("EFECTIVO", "10", "Paciente frecuente")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"))
                .andExpect(jsonPath("$.pago.importeOriginal").value(60.0))
                .andExpect(jsonPath("$.pago.descuento").value(10.0))
                .andExpect(jsonPath("$.pago.motivoDescuento").value("Paciente frecuente"))
                .andExpect(jsonPath("$.pago.monto").value(50.0))
                .andExpect(jsonPath("$.pago.estado").value("REGISTRADO"));

        // Todo queda en la auditoria, con el descuento y su motivo.
        mockMvc.perform(get("/api/auditoria")
                        .param("tipoRecurso", "PAGO")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].accion").value("PAGO_REGISTRADO"))
                .andExpect(jsonPath("$.contenido[0].detalle").value(
                        "Atención por S/ 60.00 con descuento de S/ 10.00 (Paciente frecuente): Efectivo por S/ 50.00"
                                + " en América. Atención · Cita " + idCita + " · " + codigoPaciente + " Ana Quispe"))
                .andExpect(jsonPath("$.contenido[1].accion").value("PAGO_ANULADO"))
                .andExpect(jsonPath("$.contenido[2].accion").value("PAGO_REGISTRADO"));
    }

    @Test
    void elDescuentoExigeMotivoYNoSuperaElImporte() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-07T14:00:00Z", null);
        registrarAtencion(recepcion, idCita, idQuiropodia);

        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", "10", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("descuento_invalido"));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", "60.01", "Demasiado")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("descuento_invalido"));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", "-1", "Negativo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("descuento_invalido"));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descuento\": 5, \"motivoDescuento\": \"Sin método\"}"))
                .andExpect(status().isBadRequest())
                // Sin metodo ni partes (pago dividido, decision del 2026-12-10).
                .andExpect(jsonPath("$.codigo").value("partes_de_pago_invalidas"));

        // Sin limite: hasta el total, con motivo.
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("EFECTIVO", "60", "Cortesía de la clínica")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.monto").value(0))
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"));
    }

    /** Recepcion cambia el precio al cobrar, mas alto o mas bajo y sin motivo (pedido del 2026-12-15). */
    @Test
    void recepcionCobraLaCitaAOtroPrecioMasAltoOMasBajoSinMotivo() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long masCara = idDeLaCitaCreada(recepcion, "2031-05-08T14:00:00Z", null);
        long masBarata = idDeLaCitaCreada(recepcion, "2031-05-08T16:00:00Z", null);
        registrarAtencion(recepcion, masCara, idQuiropodia);
        registrarAtencion(recepcion, masBarata, idQuiropodia);

        mockMvc.perform(post("/api/citas/" + masCara + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\", \"precio\": -1}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/citas/" + masCara + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\", \"precio\": 75}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.importeOriginal").value(60.0))
                .andExpect(jsonPath("$.pago.descuento").value(-15.0))
                .andExpect(jsonPath("$.pago.motivoDescuento").doesNotExist())
                .andExpect(jsonPath("$.pago.monto").value(75.0))
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"));

        mockMvc.perform(post("/api/citas/" + masBarata + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partes\": [{\"metodo\": \"EFECTIVO\", \"monto\": 20},"
                                + " {\"metodo\": \"YAPE\", \"monto\": 25}], \"precio\": 45}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.descuento").value(15.0))
                .andExpect(jsonPath("$.pago.motivoDescuento").doesNotExist())
                .andExpect(jsonPath("$.pago.monto").value(45.0));
    }

    @Test
    void elAnticipoDeBiomecanicaSeCobraAlAgendarYCubreLaAtencion() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        String administrador = autorizacion(ADMINISTRADOR);
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-08T21:00:00Z", idEstudioBiomecanico);

        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estadoCobro").value("PENDIENTE_DE_COBRO"))
                .andExpect(jsonPath("$.importeACobrar").value(250.0));

        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("TRANSFERENCIA", null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"))
                .andExpect(jsonPath("$.pago.tipo").value("ANTICIPO"))
                .andExpect(jsonPath("$.pago.monto").value(250.0))
                .andExpect(jsonPath("$.pago.concepto").value(
                        "Anticipo de Biomecánica · Cita " + idCita + " · " + codigoPaciente + " Ana Quispe"));

        // Sube el precio del catalogo: el anticipo cubre igual y reprogramar conserva el pago.
        mockMvc.perform(put("/api/procedimientos/" + idEstudioBiomecanico)
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Estudio biomecánico\", \"idsEspecialidades\": ["
                                + especialidad("Biomecánica").getId() + "], \"precioReferencia\": 300}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/citas/" + idCita)
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idEspecialista\": " + idPodologo + ", \"fechaHoraInicio\": \"2031-05-09T21:00:00Z\","
                                + " \"duracionMinutos\": 45, \"idProcedimientoPrevisto\": " + idEstudioBiomecanico
                                + ", \"motivoCambio\": \"El paciente pidió otro día\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"))
                .andExpect(jsonPath("$.pago.tipo").value("ANTICIPO"));

        registrarAtencion(recepcion, idCita, idEstudioBiomecanico);
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estado").value("ATENDIDO"))
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"))
                .andExpect(jsonPath("$.pago.tipo").value("ANTICIPO"))
                .andExpect(jsonPath("$.pago.monto").value(250.0))
                .andExpect(jsonPath("$.importeACobrar").value(300.0));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("EFECTIVO", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_ya_pagada"));
    }

    @Test
    void cancelarLaCitaNoTocaElAnticipoYUnaCitaCanceladaNoSeCobra() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long conAnticipo = idDeLaCitaCreada(recepcion, "2031-05-10T21:00:00Z", idEstudioBiomecanico);
        mockMvc.perform(post("/api/citas/" + conAnticipo + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("PLIN", null, null)))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/citas/" + conAnticipo + "/cancelar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"))
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"))
                .andExpect(jsonPath("$.pago.estado").value("REGISTRADO"));

        // Devuelven el dinero: lo anulan a mano.
        mockMvc.perform(put("/api/citas/" + conAnticipo + "/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se devolvió el anticipo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCobro").value("PAGO_ANULADO"));

        // Una cita de Biomecanica ya cancelada no admite anticipo.
        long cancelada = idDeLaCitaCreada(recepcion, "2031-05-11T21:00:00Z", idEstudioBiomecanico);
        mockMvc.perform(put("/api/citas/" + cancelada + "/cancelar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/citas/" + cancelada + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("PLIN", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("estado_cita_invalido"));
    }

    @Test
    void soloRecepcionYAdministracionCobranYSoloEnLaSedeDeLaCita() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-12T14:00:00Z", null);
        registrarAtencion(recepcion, idCita, idQuiropodia);

        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", null, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(PODOLOGO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", null, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_OTRA_SEDE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", null, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
        mockMvc.perform(put("/api/citas/" + idCita + "/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Nunca se cobró\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cita_sin_pago"));

        // El Administrador cobra en cualquier sede (ADR-055) y Caja consulta el resultado.
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("TARJETA_DEBITO", null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.registradoPor").value("Admin"));
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"));
        mockMvc.perform(post("/api/citas/999999/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pago("YAPE", null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("cita_no_encontrada"));
    }

    // --- Pago dividido entre metodos (decision del 2026-12-10) ---

    @Test
    void elCobroSeDivideEntreMetodosYCajaSumaCadaParteASuMetodo() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-07T14:00:00Z", null);
        registrarAtencion(recepcion, idCita, idQuiropodia);

        // 60 con 10 de descuento: se cobran 50, en dos partes que deben sumarlos.
        String noCuadra = "{\"descuento\": 10, \"motivoDescuento\": \"Promoción\", \"partes\": ["
                + "{\"metodo\": \"EFECTIVO\", \"monto\": 20}, {\"metodo\": \"TRANSFERENCIA\", \"monto\": 20}]}";
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noCuadra))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("partes_de_pago_invalidas"))
                .andExpect(jsonPath("$.mensaje").value("Las partes suman S/ 40.00 y el cobro es de S/ 50.00."));

        String repetido = "{\"partes\": [{\"metodo\": \"YAPE\", \"monto\": 30}, {\"metodo\": \"YAPE\", \"monto\": 30}]}";
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(repetido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("partes_de_pago_invalidas"));

        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Indica el método de pago."));

        // Cada parte, S/ 1.00 o mas y en decimos (decision del 2026-12-12): ni 0.50 ni 1.15,
        // aunque sumen; tampoco 0.004 redondeado a cero.
        for (String partes : new String[] {
            "{\"metodo\": \"EFECTIVO\", \"monto\": 49.50}, {\"metodo\": \"YAPE\", \"monto\": 0.50}",
            "{\"metodo\": \"EFECTIVO\", \"monto\": 48.85}, {\"metodo\": \"YAPE\", \"monto\": 1.15}",
            "{\"metodo\": \"EFECTIVO\", \"monto\": 50}, {\"metodo\": \"YAPE\", \"monto\": 0.004}"
        }) {
            mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                            .header(HttpHeaders.AUTHORIZATION, recepcion)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"descuento\": 10, \"motivoDescuento\": \"Promoción\", \"partes\": ["
                                    + partes + "]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("partes_de_pago_invalidas"))
                    .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("en décimos")));
        }

        String dividido = "{\"descuento\": 10, \"motivoDescuento\": \"Promoción\", \"partes\": ["
                + "{\"metodo\": \"EFECTIVO\", \"monto\": 20}, {\"metodo\": \"TARJETA_DEBITO\", \"monto\": 30}]}";
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dividido))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.monto").value(50.0))
                .andExpect(jsonPath("$.pago.metodo").doesNotExist())
                .andExpect(jsonPath("$.pago.partes.length()").value(2))
                .andExpect(jsonPath("$.pago.partes[0].metodo").value("EFECTIVO"))
                .andExpect(jsonPath("$.pago.partes[0].monto").value(20.0))
                .andExpect(jsonPath("$.pago.descripcionMetodo")
                        .value("Efectivo S/ 20.00 + Tarjeta de débito S/ 30.00"));

        // La caja del dia suma cada parte a su metodo (tarjeta de debito incluida, V53).
        String hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).toString();
        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'EFECTIVO')].monto").value(20.0))
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'TARJETA_DEBITO')].monto").value(30.0));
    }

    /**
     * Los productos se suman al cobro de la cita (pedido de la clinica del
     * 2026-12-16): un solo total, dividido entre metodos. Queda una venta
     * unida a la cita (stock y reporte de productos como siempre) y anular el
     * cobro la anula tambien y devuelve el stock.
     */
    @Test
    void losProductosSeSumanAlCobroDeLaCitaYSeAnulanConEl() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        String administrador = autorizacion(ADMINISTRADOR);
        long idCrema = idDe(mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Crema podológica\", \"unidad\": \"frasco\", \"uso\": \"VENTA\","
                                + " \"precioVenta\": 14}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-08T14:00:00Z", null);
        registrarAtencion(recepcion, idCita, idQuiropodia);
        String productos = ", \"productos\": [{\"idProducto\": " + idCrema + ", \"cantidad\": 2}]";

        // 60 de la atencion y 28 de productos: las partes deben sumar 88.
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partes\": [{\"metodo\": \"EFECTIVO\", \"monto\": 60}]" + productos + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("partes_de_pago_invalidas"));

        // 50 en efectivo y 38 por Yape: la atencion se lleva los 50 y 10 del Yape; los productos, 28 del Yape.
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partes\": [{\"metodo\": \"EFECTIVO\", \"monto\": 50},"
                                + " {\"metodo\": \"YAPE\", \"monto\": 38}]" + productos + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.monto").value(60.0))
                .andExpect(jsonPath("$.pago.descripcionMetodo").value("Efectivo S/ 50.00 + Yape S/ 10.00"));

        mockMvc.perform(get("/api/citas/" + idCita + "/pago/productos").header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].total").value(28.0))
                .andExpect(jsonPath("$[0].pago.monto").value(28.0))
                .andExpect(jsonPath("$[0].pago.descripcionMetodo").value("Yape"))
                .andExpect(jsonPath("$[0].paciente.id").value(idPaciente));
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idCrema + ")].cantidad").value(-2));

        // La caja del dia: cada metodo con lo que se escribio, aunque este repartido en dos pagos.
        String hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).toString();
        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy)
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'EFECTIVO')].monto").value(50.0))
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'YAPE')].monto").value(38.0));

        // Anular el cobro anula los productos y el stock vuelve.
        mockMvc.perform(put("/api/citas/" + idCita + "/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se cobró mal.\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/" + idCita + "/pago/productos").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idCrema + ")].cantidad").value(0));
    }

    // --- Utilidades ---

    private static String pago(String metodo, String descuento, String motivo) {
        return "{\"metodoPago\": \"" + metodo + "\""
                + (descuento == null ? "" : ", \"descuento\": " + descuento)
                + (motivo == null ? "" : ", \"motivoDescuento\": \"" + motivo + "\"")
                + "}";
    }

    private void registrarAtencion(String autorizacion, long idCita, long idProcedimiento) throws Exception {
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idProcedimiento + "]}"))
                .andExpect(status().isOk());
    }

    private long idDeLaCitaCreada(String autorizacion, String inicio, Long idProcedimientoPrevisto) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idPodologo
                                + ", \"idPaciente\": " + idPaciente + ", \"fechaHoraInicio\": \"" + inicio + "\""
                                + ", \"duracionMinutos\": 45"
                                + (idProcedimientoPrevisto == null ? "" : ", \"idProcedimientoPrevisto\": " + idProcedimientoPrevisto)
                                + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    private com.caminando.usuario.domain.Rol rol(RolSistema rol) {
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
