package com.caminando.paquete;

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
import java.time.LocalDate;
import java.time.ZoneId;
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
 * Paquetes de procedimientos en cuotas y recordatorios (reunion del
 * 2026-10-08, ADR-125): catalogo del Administrador; asignar en una sede con
 * cuotas iguales y vencimientos; la atencion consume la sesion y no se cobra
 * aparte; cobrar y anular la cuota en la sede del paquete; abandonar deja la
 * deuda; avisos de cuotas y recordatorios para quien ve cobranza.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class PaqueteIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.paquetes";
    private static final String RECEPCION = "recepcion.paquetes";
    private static final String RECEPCION_KIDS = "recepcion.kids.paquetes";
    private static final String CAJA = "caja.paquetes";
    private static final String PODOLOGO = "podologo.paquetes";
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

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
    private Long idQuiropodia;
    private Long idCuracion;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        Sede kids = sedes.findByCodigo("KI").orElseThrow();
        idAmerica = america.getId();

        usuario(ADMINISTRADOR, "Admin", RolSistema.ADMINISTRADOR, null);
        usuario(RECEPCION, "Rocío", RolSistema.RECEPCION, america);
        usuario(RECEPCION_KIDS, "Elena", RolSistema.RECEPCION, kids);
        usuario(CAJA, "Carla", RolSistema.CAJA, america);
        Usuario cuenta = usuario(PODOLOGO, "Luis", RolSistema.ESPECIALISTA, null);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        podologo.getEspecialidades().add(especialidad("Podología"));
        idPodologo = especialistas.save(podologo).getId();

        Procedimiento quiropodia = new Procedimiento("Quiropodia", especialidad("Podología"));
        quiropodia.setPrecioReferencia(new BigDecimal("60.00"));
        idQuiropodia = procedimientos.save(quiropodia).getId();
        Procedimiento curacion = new Procedimiento("Curación", especialidad("Podología"));
        curacion.setPrecioReferencia(new BigDecimal("40.00"));
        idCuracion = procedimientos.save(curacion).getId();

        idPaciente = idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Ana\", \"apellidos\": \"Quispe\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    // --- Catalogo ---

    @Test
    void elAdministradorGestionaElCatalogoYRecepcionSoloLoConsulta() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long id = paqueteDelCatalogo(administrador, "Quiropodia x2", 2, "100.00", 3);

        mockMvc.perform(post("/api/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(catalogo("quiropodia X2", 4, "200.00", 2, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("paquete_duplicado"));

        String recepcion = autorizacion(RECEPCION);
        mockMvc.perform(post("/api/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(catalogo("Otro", 4, "200.00", 2, null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/paquetes").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].procedimientos[0].procedimiento.nombre").value("Quiropodia"))
                .andExpect(jsonPath("$[0].numeroCuotas").value(3));

        // Desactivado, ya no se asigna.
        mockMvc.perform(put("/api/paquetes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(catalogo("Quiropodia x2", 2, "100.00", 3, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        mockMvc.perform(post("/api/pacientes/" + idPaciente + "/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asignacion(id, idAmerica, hoy(), hoy().plusMonths(1), hoy().plusMonths(2))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("paquete_inactivo"));
    }

    // --- Asignar ---

    @Test
    void asignarCongelaElPaqueteConCuotasIgualesYUnVencimientoPorCuota() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long idCatalogo = paqueteDelCatalogo(administrador, "Quiropodia x2", 2, "100.00", 3);
        String recepcion = autorizacion(RECEPCION);

        mockMvc.perform(post("/api/pacientes/" + idPaciente + "/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asignacion(idCatalogo, idAmerica, hoy(), hoy().plusMonths(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("vencimientos_invalidos"));

        // Recepcion de otra sede no vende en America.
        mockMvc.perform(post("/api/pacientes/" + idPaciente + "/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_KIDS))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asignacion(idCatalogo, idAmerica, hoy(), hoy().plusMonths(1), hoy().plusMonths(2))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));

        mockMvc.perform(post("/api/pacientes/" + idPaciente + "/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asignacion(idCatalogo, idAmerica, hoy(), hoy().plusDays(20), hoy().plusMonths(2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.sede.id").value(idAmerica))
                .andExpect(jsonPath("$.sesiones").value(2))
                .andExpect(jsonPath("$.sesionesUsadas").value(0))
                .andExpect(jsonPath("$.cuotas[0].importe").value(33.33))
                .andExpect(jsonPath("$.cuotas[1].importe").value(33.33))
                .andExpect(jsonPath("$.cuotas[2].importe").value(33.34))
                .andExpect(jsonPath("$.cuotas[1].venceEl").value(hoy().plusDays(20).toString()))
                .andExpect(jsonPath("$.cuotas[0].estado").value("POR_VENCER"))
                .andExpect(jsonPath("$.cuotas[1].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.cuotasPendientes").value(3))
                .andExpect(jsonPath("$.saldoPendiente").value(100.0))
                .andExpect(jsonPath("$.asignadoPor").value("Rocío"));

        // Cambiar el catalogo no toca lo asignado.
        mockMvc.perform(put("/api/paquetes/" + idCatalogo)
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(catalogo("Quiropodia x2", 5, "300.00", 3, true)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/paquetes").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$[0].sesiones").value(2))
                .andExpect(jsonPath("$[0].precio").value(100.0));
    }

    // --- Sesiones ---

    @Test
    void cadaAtencionConsumeUnaSesionSinCobrarseYAlAcabarseSeCobraNormal() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCatalogo = paqueteDelCatalogo(autorizacion(ADMINISTRADOR), "Quiropodia x2", 2, "100.00", 1);
        long idPaquete = asignar(recepcion, idCatalogo, hoy());

        long primera = idDeLaCitaCreada(recepcion, "2031-05-06T14:00:00Z");
        registrarAtencion(recepcion, primera);
        mockMvc.perform(get("/api/citas/" + primera + "/atencion").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.importeTotal").value(0))
                .andExpect(jsonPath("$.procedimientos[0].paquete.idPaquete").value(idPaquete))
                .andExpect(jsonPath("$.procedimientos[0].paquete.numero").value(1))
                .andExpect(jsonPath("$.procedimientos[0].paquete.sesiones").value(2));
        // Nada que cobrar en la cita: se paga con las cuotas.
        mockMvc.perform(get("/api/citas/" + primera).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estadoCobro").value("SIN_IMPORTE"));

        long segunda = idDeLaCitaCreada(recepcion, "2031-05-07T14:00:00Z");
        registrarAtencion(recepcion, segunda);
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/paquetes").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$[0].sesionesUsadas").value(2))
                .andExpect(jsonPath("$[0].estado").value("COMPLETADO"))
                .andExpect(jsonPath("$[0].sesionesDetalle[1].idCita").value(segunda));

        // Sin sesiones, la tercera se cobra como siempre.
        long tercera = idDeLaCitaCreada(recepcion, "2031-05-08T14:00:00Z");
        registrarAtencion(recepcion, tercera);
        mockMvc.perform(get("/api/citas/" + tercera).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estadoCobro").value("PENDIENTE_DE_COBRO"))
                .andExpect(jsonPath("$.importeACobrar").value(60.0));

        // Corregir la segunda quitando el procedimiento libera la sesion.
        mockMvc.perform(put("/api/citas/" + segunda + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": []}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/paquetes").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$[0].sesionesUsadas").value(1))
                .andExpect(jsonPath("$[0].estado").value("ACTIVO"));
    }

    /**
     * Paquete con varios procedimientos (decision del 2026-12-10): cada
     * atencion descuenta del procedimiento que de verdad se hizo, y la sesion
     * se numera dentro de ese procedimiento.
     */
    @Test
    void unPaqueteConVariosProcedimientosDescuentaDeCadaUnoPorSeparado() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);

        mockMvc.perform(post("/api/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Repetido\", \"procedimientos\": [{\"idProcedimiento\": " + idQuiropodia
                                + ", \"sesiones\": 1}, {\"idProcedimiento\": " + idQuiropodia
                                + ", \"sesiones\": 2}], \"precio\": 90, \"numeroCuotas\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("procedimiento_repetido_en_paquete"));

        long idCatalogo = idDe(mockMvc.perform(post("/api/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Mixto\", \"procedimientos\": [{\"idProcedimiento\": " + idQuiropodia
                                + ", \"sesiones\": 1}, {\"idProcedimiento\": " + idCuracion
                                + ", \"sesiones\": 2}], \"precio\": 120, \"numeroCuotas\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sesiones").value(3))
                .andExpect(jsonPath("$.procedimientos.length()").value(2))
                .andExpect(jsonPath("$.procedimientos[1].procedimiento.nombre").value("Curación"))
                .andExpect(jsonPath("$.procedimientos[1].sesiones").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString());
        long idPaquete = asignar(recepcion, idCatalogo, hoy());

        // Primera visita: quiropodia y curacion, cada una de lo suyo.
        long primera = idDeLaCitaCreada(recepcion, "2031-05-06T14:00:00Z");
        registrarAtencion(recepcion, primera, idQuiropodia, idCuracion);
        mockMvc.perform(get("/api/citas/" + primera + "/atencion").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.importeTotal").value(0))
                .andExpect(jsonPath("$.procedimientos[?(@.nombre == 'Curación')].paquete.numero").value(1))
                .andExpect(jsonPath("$.procedimientos[?(@.nombre == 'Curación')].paquete.sesiones").value(2));

        // Segunda: la quiropodia ya se gasto y se cobra; la curacion sigue en el paquete.
        long segunda = idDeLaCitaCreada(recepcion, "2031-05-07T14:00:00Z");
        registrarAtencion(recepcion, segunda, idQuiropodia, idCuracion);
        mockMvc.perform(get("/api/citas/" + segunda).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.importeACobrar").value(60.0));
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/paquetes").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$[0].id").value(idPaquete))
                .andExpect(jsonPath("$[0].sesionesUsadas").value(3))
                .andExpect(jsonPath("$[0].estado").value("COMPLETADO"))
                .andExpect(jsonPath("$[0].procedimientos[0].sesionesUsadas").value(1))
                .andExpect(jsonPath("$[0].procedimientos[1].sesionesUsadas").value(2))
                .andExpect(jsonPath("$[0].sesionesDetalle[2].procedimiento").value("Curación"));
    }

    @Test
    void conDosPaquetesSeConsumePrimeroElMasAntiguo() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCatalogo = paqueteDelCatalogo(autorizacion(ADMINISTRADOR), "Quiropodia x2", 2, "100.00", 1);
        long antiguo = asignar(recepcion, idCatalogo, hoy());
        asignar(recepcion, idCatalogo, hoy());

        long cita = idDeLaCitaCreada(recepcion, "2031-05-06T14:00:00Z");
        registrarAtencion(recepcion, cita);
        mockMvc.perform(get("/api/citas/" + cita + "/atencion").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.procedimientos[0].paquete.idPaquete").value(antiguo));
    }

    // --- Cuotas ---

    @Test
    void laCuotaSeCobraEnLaSedeDelPaqueteUnaVezYSeAnulaConMotivo() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCatalogo = paqueteDelCatalogo(autorizacion(ADMINISTRADOR), "Quiropodia x2", 2, "100.00", 2);
        long idPaquete = asignar(recepcion, idCatalogo, hoy(), hoy().plusMonths(1));

        mockMvc.perform(post("/api/paquetes-paciente/" + idPaquete + "/cuotas/1/pago")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_KIDS))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/paquetes-paciente/" + idPaquete + "/cuotas/1/pago")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/paquetes-paciente/" + idPaquete + "/cuotas/1/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\", \"descuento\": 5, \"motivoDescuento\": \"Pronto pago\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuotas[0].estado").value("PAGADA"))
                .andExpect(jsonPath("$.cuotas[0].pago.tipo").value("CUOTA"))
                .andExpect(jsonPath("$.cuotas[0].pago.monto").value(45.0))
                .andExpect(jsonPath("$.cuotas[0].pago.concepto").value("Cuota 1 de 2 · Quiropodia x2 · Ana Quispe"))
                .andExpect(jsonPath("$.cuotasPagadas").value(1))
                .andExpect(jsonPath("$.saldoPendiente").value(50.0));

        mockMvc.perform(post("/api/paquetes-paciente/" + idPaquete + "/cuotas/1/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"EFECTIVO\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cuota_ya_pagada"));

        // Entra en la caja de America como cuota.
        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy().toString())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'CUOTA')].monto").value(45.0));

        mockMvc.perform(put("/api/paquetes-paciente/" + idPaquete + "/cuotas/1/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se cobró a otro paciente\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuotas[0].estado").value("POR_VENCER"))
                .andExpect(jsonPath("$.cuotas[0].pago.estado").value("ANULADO"));
        mockMvc.perform(put("/api/paquetes-paciente/" + idPaquete + "/cuotas/1/pago/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Otra vez\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cuota_sin_pago"));
    }

    @Test
    void abandonarDejaDeConsumirSesionesPeroLasCuotasSeSiguenDebiendo() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCatalogo = paqueteDelCatalogo(autorizacion(ADMINISTRADOR), "Quiropodia x2", 2, "100.00", 2);
        long idPaquete = asignar(recepcion, idCatalogo, hoy(), hoy().plusMonths(1));

        mockMvc.perform(put("/api/paquetes-paciente/" + idPaquete + "/abandonar")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se mudó\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ABANDONADO"))
                .andExpect(jsonPath("$.motivoAbandono").value("Se mudó"))
                .andExpect(jsonPath("$.abandonadoPor").value("Rocío"))
                .andExpect(jsonPath("$.saldoPendiente").value(100.0));
        mockMvc.perform(put("/api/paquetes-paciente/" + idPaquete + "/abandonar")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Otra vez\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("paquete_ya_abandonado"));

        long cita = idDeLaCitaCreada(recepcion, "2031-05-06T14:00:00Z");
        registrarAtencion(recepcion, cita);
        mockMvc.perform(get("/api/citas/" + cita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.importeACobrar").value(60.0));

        // La cuota se sigue cobrando.
        mockMvc.perform(post("/api/paquetes-paciente/" + idPaquete + "/cuotas/2/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"EFECTIVO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuotas[1].estado").value("PAGADA"));
    }

    @Test
    void elEspecialistaNoVeLosPaquetesNiLosRecordatorios() throws Exception {
        String podologo = autorizacion(PODOLOGO);
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/paquetes").header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/recordatorios").header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isForbidden());
    }

    // --- Avisos ---

    @Test
    void losAvisosTraenLasCuotasVencidasYPorVencerYLosRecordatoriosDeHoy() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idCatalogo = paqueteDelCatalogo(autorizacion(ADMINISTRADOR), "Quiropodia x2", 2, "90.00", 3);
        asignar(recepcion, idCatalogo, hoy().minusDays(3), hoy().plusDays(2), hoy().plusDays(40));

        mockMvc.perform(post("/api/pacientes/" + idPaciente + "/recordatorios")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"" + hoy() + "\", \"texto\": \"Llamar por la cuota\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/pacientes/" + idPaciente + "/recordatorios")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\": \"" + hoy().plusDays(5) + "\", \"texto\": \"Todavía no\"}"))
                .andExpect(status().isCreated());

        String desde = hoy().atStartOfDay(LIMA).toInstant().toString();
        String hasta = hoy().plusDays(1).atStartOfDay(LIMA).toInstant().toString();
        String idNota = mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", desde)
                        .param("hasta", hasta)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasAvisoCuota").value(3))
                .andExpect(jsonPath("$.cuotas.length()").value(2))
                .andExpect(jsonPath("$.cuotas[0].estado").value("VENCIDA"))
                .andExpect(jsonPath("$.cuotas[0].numero").value(1))
                .andExpect(jsonPath("$.cuotas[0].cuotas").value(3))
                .andExpect(jsonPath("$.cuotas[1].estado").value("POR_VENCER"))
                .andExpect(jsonPath("$.cuotas[1].paciente.id").value(idPaciente))
                .andExpect(jsonPath("$.recordatorios.length()").value(1))
                .andExpect(jsonPath("$.recordatorios[0].texto").value("Llamar por la cuota"))
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceAll("(?s).*\"recordatorios\"\\s*:\\s*\\[\\s*\\{\\s*\"id\"\\s*:\\s*(\\d+).*", "$1");

        mockMvc.perform(put("/api/recordatorios/" + idNota + "/hecho").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hechoPor").value("Rocío"));
        mockMvc.perform(put("/api/recordatorios/" + idNota + "/hecho").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("recordatorio_ya_hecho"));
        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", desde)
                        .param("hasta", hasta)
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.recordatorios.length()").value(0));

        // Los avisos de cuotas son de la sede que vendio el paquete.
        mockMvc.perform(get("/api/citas/avisos-del-dia")
                        .param("idSede", String.valueOf(sedes.findByCodigo("KI").orElseThrow().getId()))
                        .param("desde", desde)
                        .param("hasta", hasta)
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION_KIDS)))
                .andExpect(jsonPath("$.cuotas.length()").value(0));
    }

    // --- Utilidades ---

    private static LocalDate hoy() {
        return LocalDate.now(LIMA);
    }

    private String catalogo(String nombre, int sesiones, String precio, int cuotas, Boolean activo) {
        return "{\"nombre\": \"" + nombre + "\", \"procedimientos\": [{\"idProcedimiento\": " + idQuiropodia
                + ", \"sesiones\": " + sesiones + "}], \"precio\": " + precio + ", \"numeroCuotas\": " + cuotas
                + (activo == null ? "" : ", \"activo\": " + activo) + "}";
    }

    private long paqueteDelCatalogo(String autorizacion, String nombre, int sesiones, String precio, int cuotas)
            throws Exception {
        return idDe(mockMvc.perform(post("/api/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(catalogo(nombre, sesiones, precio, cuotas, null)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private static String asignacion(long idPaquete, long idSede, LocalDate... vencimientos) {
        StringBuilder fechas = new StringBuilder();
        for (LocalDate fecha : vencimientos) {
            fechas.append(fechas.isEmpty() ? "" : ", ").append('"').append(fecha).append('"');
        }
        return "{\"idPaquete\": " + idPaquete + ", \"idSede\": " + idSede + ", \"vencimientos\": [" + fechas + "]}";
    }

    private long asignar(String autorizacion, long idCatalogo, LocalDate... vencimientos) throws Exception {
        return idDe(mockMvc.perform(post("/api/pacientes/" + idPaciente + "/paquetes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asignacion(idCatalogo, idAmerica, vencimientos)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private void registrarAtencion(String autorizacion, long idCita) throws Exception {
        registrarAtencion(autorizacion, idCita, idQuiropodia);
    }

    private void registrarAtencion(String autorizacion, long idCita, Long... idsProcedimientos) throws Exception {
        StringBuilder ids = new StringBuilder();
        for (Long id : idsProcedimientos) {
            ids.append(ids.isEmpty() ? "" : ", ").append(id);
        }
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + ids + "]}"))
                .andExpect(status().isOk());
    }

    private long idDeLaCitaCreada(String autorizacion, String inicio) throws Exception {
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idPodologo
                                + ", \"idPaciente\": " + idPaciente + ", \"fechaHoraInicio\": \"" + inicio + "\""
                                + ", \"duracionMinutos\": 45}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private Usuario usuario(String identificador, String nombres, RolSistema rol, Sede sede) {
        Usuario usuario = new Usuario(identificador, passwordEncoder.encode(CONTRASENA), true);
        usuario.setNombres(nombres);
        usuario.getRoles().add(roles.findByNombre(rol.nombre()).orElseThrow());
        if (sede != null) {
            usuario.getSedes().add(sede);
        }
        return usuarios.save(usuario);
    }

    private Especialidad especialidad(String nombre) {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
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
