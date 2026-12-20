package com.caminando.caja;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.audit.RegistroAuditoriaRepository;
import com.caminando.config.ClinicaProperties;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialidadRepository;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.repository.ProcedimientoRepository;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.security.RolSistema;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * Caja y cierre diario con arqueo (RF-18; decisiones del equipo del
 * 2026-09-13, puntos 7 a 10 y 14; ADR-115): el resumen del dia agrupa los
 * pagos vigentes por metodo y por concepto y cuenta los anulados aparte; Caja
 * y Administracion cierran una vez por sede y dia, nunca un dia futuro; un dia
 * cerrado rechaza registrar o anular pagos salvo al Administrador; el cierre
 * se descarga en PDF y CSV; Recepcion no ve la caja.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class CierreCajaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.caja";
    private static final String RECEPCION = "recepcion.caja";
    private static final String CAJA = "caja.caja";
    private static final String CAJA_OTRA_SEDE = "caja.otra.caja";
    private static final String PODOLOGO = "podologo.caja";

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
    private RegistroAuditoriaRepository auditoria;

    @Autowired
    private ClinicaProperties clinica;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idPodologo;
    private Long idPaciente;
    private Long idQuiropodia;
    private LocalDate hoy;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        Sede kids = sedes.findByCodigo("KI").orElseThrow();
        idAmerica = america.getId();
        hoy = LocalDate.now(clinica.zona());

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.setNombres("Admin");
        administrador.getRoles().add(rol(RolSistema.ADMINISTRADOR));
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(rol(RolSistema.RECEPCION));
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario caja = new Usuario(CAJA, passwordEncoder.encode(CONTRASENA), true);
        caja.setNombres("Carla");
        caja.setApellidos("Núñez");
        caja.getRoles().add(rol(RolSistema.CAJA));
        caja.getSedes().add(america);
        usuarios.save(caja);

        Usuario cajaOtra = new Usuario(CAJA_OTRA_SEDE, passwordEncoder.encode(CONTRASENA), true);
        cajaOtra.setNombres("Elena");
        cajaOtra.getRoles().add(rol(RolSistema.CAJA));
        cajaOtra.getSedes().add(kids);
        usuarios.save(cajaOtra);

        Usuario cuenta = new Usuario(PODOLOGO, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(rol(RolSistema.ESPECIALISTA));
        usuarios.save(cuenta);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        podologo.getEspecialidades().add(especialidad("Podología"));
        idPodologo = especialistas.save(podologo).getId();

        Procedimiento quiropodia = new Procedimiento("Quiropodia caja", especialidad("Podología"));
        quiropodia.setPrecioReferencia(new BigDecimal("60.00"));
        idQuiropodia = procedimientos.save(quiropodia).getId();

        idPaciente = idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + ", \"nombres\": \"Ana\", \"apellidos\": \"Quispe\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    @Test
    void elResumenDelDiaAgrupaLosPagosYElCierreCongelaElArqueo() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        String caja = autorizacion(CAJA);
        long idCrema = idDelProductoCreado("Crema caja", "10");
        long idTalco = idDelProductoCreado("Talco caja", "35.50");
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento(idCrema, 10)))
                .andExpect(status().isCreated());

        // Dos ventas (efectivo y Yape) y una atencion cobrada en efectivo con descuento.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 2))))
                .andExpect(status().isCreated());
        long idVentaYape = idDe(mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("YAPE", linea(idTalco, 1))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-06T14:00:00Z");
        registrarAtencion(recepcion, idCita);
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"EFECTIVO\", \"descuento\": 10, \"motivoDescuento\": \"Paciente frecuente\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sede.codigo").value("AM"))
                .andExpect(jsonPath("$.cerrado").value(false))
                .andExpect(jsonPath("$.cierre").doesNotExist())
                .andExpect(jsonPath("$.totales.cantidadPagos").value(3))
                .andExpect(jsonPath("$.totales.importeOriginal").value(115.5))
                .andExpect(jsonPath("$.totales.descuentos").value(10.0))
                .andExpect(jsonPath("$.totales.totalCobrado").value(105.5))
                .andExpect(jsonPath("$.totales.efectivoEsperado").value(70.0))
                .andExpect(jsonPath("$.totales.porMetodo.length()").value(2))
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'EFECTIVO')].cantidad").value(2))
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'EFECTIVO')].monto").value(70.0))
                .andExpect(jsonPath("$.totales.porMetodo[?(@.metodo == 'YAPE')].monto").value(35.5))
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'VENTA')].cantidad").value(2))
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'VENTA')].monto").value(55.5))
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'ATENCION')].importeOriginal").value(60.0))
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'ATENCION')].descuento").value(10.0))
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'ATENCION')].monto").value(50.0))
                .andExpect(jsonPath("$.totales.cantidadAnulados").value(0))
                .andExpect(jsonPath("$.totales.pagos.length()").value(3));

        // Un pago anulado sale de los totales y se cuenta aparte.
        mockMvc.perform(post("/api/ventas/" + idVentaYape + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se cobró dos veces\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(jsonPath("$.totales.cantidadPagos").value(2))
                .andExpect(jsonPath("$.totales.totalCobrado").value(70.0))
                .andExpect(jsonPath("$.totales.cantidadAnulados").value(1))
                .andExpect(jsonPath("$.totales.montoAnulado").value(35.5))
                .andExpect(jsonPath("$.totales.porMetodo.length()").value(1))
                .andExpect(jsonPath("$.totales.pagos.length()").value(3));

        // Caja cierra contando 65: faltan 5. El arqueo queda congelado y auditado.
        String cuerpo = mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "65", "Faltó el vuelto de la mañana"))
                )
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.sede.codigo").value("AM"))
                .andExpect(jsonPath("$.fecha").value(hoy.toString()))
                .andExpect(jsonPath("$.efectivoEsperado").value(70.0))
                .andExpect(jsonPath("$.efectivoContado").value(65.0))
                .andExpect(jsonPath("$.diferencia").value(-5.0))
                .andExpect(jsonPath("$.totalCobrado").value(70.0))
                .andExpect(jsonPath("$.observaciones").value("Faltó el vuelto de la mañana"))
                .andExpect(jsonPath("$.cerradoPor").value("Carla Núñez"))
                .andExpect(jsonPath("$.cerradoEn").isNotEmpty())
                .andExpect(jsonPath("$.totales.totalCobrado").value(70.0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long idCierre = idDe(cuerpo);
        assertThat(auditoria.findAll())
                .anyMatch(registro -> "CIERRE_CAJA_REGISTRADO".equals(registro.getAccion())
                        && "CIERRE_CAJA".equals(registro.getTipoRecurso())
                        && idCierre == registro.getIdRecurso()
                        && registro.getDetalle().contains("diferencia S/ -5.00"));

        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(jsonPath("$.cerrado").value(true))
                .andExpect(jsonPath("$.cierre.id").value(idCierre))
                .andExpect(jsonPath("$.cierre.diferencia").value(-5.0));

        // Un cierre por sede y dia; no se reabre.
        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "70", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cierre_ya_existe"));

        // Historial y detalle.
        mockMvc.perform(get("/api/caja/cierres")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.minusDays(7).toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(idCierre))
                .andExpect(jsonPath("$[0].diferencia").value(-5.0))
                .andExpect(jsonPath("$[0].cerradoPor").value("Carla Núñez"));
        mockMvc.perform(get("/api/caja/cierres/" + idCierre).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totales.porTipo[?(@.tipo == 'ATENCION')].monto").value(50.0))
                .andExpect(jsonPath("$.totales.cantidadAnulados").value(1));

        // Descargas: PDF de verdad y CSV con BOM, cabecera y los pagos.
        byte[] pdf = mockMvc.perform(get("/api/caja/cierres/" + idCierre + "/pdf").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("cierre-caja-AM-" + hoy + ".pdf")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        String csv = mockMvc.perform(get("/api/caja/cierres/" + idCierre + "/csv").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.startsWith("text/csv")))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Cierre de caja;");
        assertThat(csv).contains("Diferencia;-5.00").contains("Efectivo;2;70.00").contains("Atención;1;60.00;10.00;50.00");
        assertThat(csv).contains("Se cobró dos veces").contains("Anulado");
    }

    @Test
    void noSeCierraUnDiaFuturoYUnDiaSinPagosCierraEnCero() throws Exception {
        String caja = autorizacion(CAJA);
        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy.plusDays(1), "0", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("cierre_fecha_invalida"));
        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "-1", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));

        // Un dia pasado que quedo sin cerrar se cierra igual, aunque no haya nada.
        LocalDate ayer = hoy.minusDays(1);
        long idCierre = idDe(mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(ayer, "0", "   ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.efectivoEsperado").value(0))
                .andExpect(jsonPath("$.diferencia").value(0))
                .andExpect(jsonPath("$.totalCobrado").value(0))
                .andExpect(jsonPath("$.observaciones").doesNotExist())
                .andExpect(jsonPath("$.totales.porMetodo.length()").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString());
        mockMvc.perform(get("/api/caja/cierres/" + idCierre + "/pdf").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/caja/cierres/999999").header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("cierre_no_encontrado"));
    }

    @Test
    void soloCajaYAdministracionVenLaCajaYSoloDeSusSedes() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        String cajaOtra = autorizacion(CAJA_OTRA_SEDE);
        String podologo = autorizacion(PODOLOGO);

        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "0", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(get("/api/caja/cierres")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(status().isForbidden());

        // Caja de otra sede: el rol pasa, el alcance no.
        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, cajaOtra))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, cajaOtra)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "0", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));

        // El Administrador cierra cualquier sede sin figurar en usuario_sede (ADR-055) y el detalle
        // de otra sede queda cerrado a quien no la tiene.
        long idCierre = idDe(mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "0", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cerradoPor").value("Admin"))
                .andReturn()
                .getResponse()
                .getContentAsString());
        mockMvc.perform(get("/api/caja/cierres/" + idCierre + "/csv").header(HttpHeaders.AUTHORIZATION, cajaOtra))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void unDiaCerradoNoAdmitePagosNiAnulacionesSalvoAlAdministrador() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        String caja = autorizacion(CAJA);
        long idCrema = idDelProductoCreado("Crema bloqueo", "10");
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento(idCrema, 10)))
                .andExpect(status().isCreated());
        long idVentaAntes = idDe(mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 1))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
        long idCita = idDeLaCitaCreada(recepcion, "2031-05-07T14:00:00Z");
        registrarAtencion(recepcion, idCita);

        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "10", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.diferencia").value(0));

        // Recepcion ya no cobra ni anula nada de hoy en esta sede.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dia_cerrado"));
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dia_cerrado"));
        mockMvc.perform(post("/api/ventas/" + idVentaAntes + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Devolución\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("dia_cerrado"));
        // Nada de eso cambio el stock ni la cita.
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idCrema + ")].cantidad").value(9));
        mockMvc.perform(get("/api/citas/" + idCita).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.estadoCobro").value("PENDIENTE_DE_COBRO"));

        // El Administrador si, y la auditoria lo deja escrito.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 1))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/citas/" + idCita + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoCobro").value("PAGADA"));
        mockMvc.perform(post("/api/ventas/" + idVentaAntes + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Devolución\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADO"));
        assertThat(auditoria.findAll())
                .filteredOn(registro -> registro.getDetalle() != null
                        && registro.getDetalle().contains("Día con caja cerrada: autorizado por el Administrador"))
                .hasSize(3);

        // El cierre sigue diciendo lo que se firmo, pero los totales recalculados ya no cuadran con el: se ve.
        mockMvc.perform(get("/api/caja/resumen")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("fecha", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(jsonPath("$.cierre.totalCobrado").value(10.0))
                .andExpect(jsonPath("$.totales.totalCobrado").value(70.0))
                .andExpect(jsonPath("$.totales.cantidadAnulados").value(1));
    }

    @Test
    void elJefeDeAreaCobraConLaCajaCerradaSoloEnSuSedeYQuedaAuditado() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long idCrema = idDelProductoCreado("Crema jefe", "10");
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento(idCrema, 10)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/caja/cierres")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cierre(hoy, "0", null)))
                .andExpect(status().isCreated());

        Usuario jefeKids = new Usuario("jefe.kids.caja", passwordEncoder.encode(CONTRASENA), true);
        jefeKids.getRoles().add(rol(RolSistema.JEFE_AREA));
        jefeKids.getSedes().add(sedes.findByCodigo("KI").orElseThrow());
        usuarios.save(jefeKids);
        Usuario jefeAmerica = new Usuario("jefe.america.caja", passwordEncoder.encode(CONTRASENA), true);
        jefeAmerica.getRoles().add(rol(RolSistema.JEFE_AREA));
        jefeAmerica.getSedes().add(sedes.findByCodigo("AM").orElseThrow());
        usuarios.save(jefeAmerica);

        // El de otra sede no llega ni a la caja cerrada: no es su sede.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("jefe.kids.caja"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 1))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion("jefe.america.caja"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 1))))
                .andExpect(status().isCreated());
        assertThat(auditoria.findAll())
                .filteredOn(registro -> registro.getDetalle() != null
                        && registro.getDetalle().contains("Día con caja cerrada: autorizado por el Jefe de área"))
                .hasSize(1);
    }

    // --- Utilidades ---

    private String cierre(LocalDate fecha, String contado, String observaciones) {
        return "{\"idSede\": " + idAmerica + ", \"fecha\": \"" + fecha + "\", \"efectivoContado\": " + contado
                + (observaciones == null ? "" : ", \"observaciones\": \"" + observaciones + "\"") + "}";
    }

    private String venta(String metodo, String... lineas) {
        return "{\"idSede\": " + idAmerica + ", \"idPaciente\": null, \"lineas\": [" + String.join(", ", lineas)
                + "], \"metodoPago\": \"" + metodo + "\"}";
    }

    private static String linea(long idProducto, int cantidad) {
        return "{\"idProducto\": " + idProducto + ", \"cantidad\": " + cantidad + "}";
    }

    private String movimiento(long idProducto, int cantidad) {
        return "{\"tipo\": \"ENTRADA\", \"idSede\": " + idAmerica + ", \"idProducto\": " + idProducto
                + ", \"cantidad\": " + cantidad + ", \"motivo\": \"Compra\"}";
    }

    private long idDelProductoCreado(String nombre, String precio) throws Exception {
        return idDe(mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"" + nombre + "\", \"unidad\": \"frasco\", \"uso\": \"VENTA\", \"precioVenta\": "
                                + precio + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private void registrarAtencion(String autorizacion, long idCita) throws Exception {
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idQuiropodia + "]}"))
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
