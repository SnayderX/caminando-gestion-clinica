package com.caminando.reporte;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import com.caminando.PostgresTestcontainerConfig;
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
 * Los cinco reportes (RF-19, RF-20; decisiones del equipo del 2026-09-13,
 * puntos 11 y 12; ADR-116): Ingresos, Atenciones, Citas, Ventas y
 * Biomecanica, con cifras exactas a partir de una atencion cobrada con
 * descuento, una venta, dos anticipos de Biomecanica (uno pendiente, otro
 * cancelado sin devolver el dinero) y una inasistencia. Solo Caja y
 * Administracion los ven, con el mismo alcance por sede que el resto del
 * sistema.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class ReporteIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.reporte";
    private static final String RECEPCION = "recepcion.reporte";
    private static final String CAJA = "caja.reporte";
    private static final String CAJA_OTRA_SEDE = "caja.otra.reporte";
    private static final String PODOLOGO = "podologo.reporte";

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
    private ClinicaProperties clinica;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idKids;
    private Long idPodologo;
    private Long idPaciente;
    private String codigoPaciente;
    private Long idQuiropodia;
    private Long idEstudioBiomecanico;
    private LocalDate hoy;

    @BeforeEach
    void prepararDatos() throws Exception {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        Sede kids = sedes.findByCodigo("KI").orElseThrow();
        idAmerica = america.getId();
        idKids = kids.getId();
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
        podologo.getEspecialidades().add(especialidad("Biomecánica"));
        idPodologo = especialistas.save(podologo).getId();

        Procedimiento quiropodia = new Procedimiento("Quiropodia reporte", especialidad("Podología"));
        quiropodia.setPrecioReferencia(new BigDecimal("60.00"));
        idQuiropodia = procedimientos.save(quiropodia).getId();
        Procedimiento estudio = new Procedimiento("Estudio biomecánico reporte", especialidad("Biomecánica"));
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
        codigoPaciente = paciente.replaceAll("^.*?\"codigo\"\\s*:\\s*\"([^\"]+)\".*$", "$1");
    }

    @Test
    void losCincoReportesMuestranCifrasExactasDelRangoYDeLaSede() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        String caja = autorizacion(CAJA);
        String administrador = autorizacion(ADMINISTRADOR);

        // --- Atencion cobrada con descuento (Ingresos, Atenciones, Citas) ---
        long idCitaAtendida = idDeLaCitaCreada(recepcion, hoy, "13:00:00", null);
        registrarAtencion(recepcion, idCitaAtendida, idQuiropodia);
        mockMvc.perform(post("/api/citas/" + idCitaAtendida + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"EFECTIVO\", \"descuento\": 10, \"motivoDescuento\": \"Paciente frecuente\"}"))
                .andExpect(status().isCreated());

        // --- Anticipo de Biomecanica pendiente de atenderse ---
        long idCitaAnticipoPendiente = idDeLaCitaCreada(recepcion, hoy, "14:00:00", idEstudioBiomecanico);
        mockMvc.perform(post("/api/citas/" + idCitaAnticipoPendiente + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"YAPE\"}"))
                .andExpect(status().isCreated());

        // --- Anticipo de Biomecanica de una cita que se cancelo sin devolver el dinero ---
        long idCitaAnticipoCancelada = idDeLaCitaCreada(recepcion, hoy, "15:00:00", idEstudioBiomecanico);
        mockMvc.perform(post("/api/citas/" + idCitaAnticipoCancelada + "/pago")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metodoPago\": \"PLIN\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/citas/" + idCitaAnticipoCancelada + "/cancelar").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());

        // --- Inasistencia ---
        long idCitaNoAsistio = idDeLaCitaCreada(recepcion, hoy, "16:00:00", null);
        mockMvc.perform(put("/api/citas/" + idCitaNoAsistio + "/no-asistio").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk());

        // --- Venta vigente y venta anulada ---
        long idCrema = idDelProductoCreado("Crema reportes", "frasco", "20");
        long idTalco = idDelProductoCreado("Talco reportes", "frasco", "15");
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento(idCrema, 10)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento(idTalco, 10)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("EFECTIVO", linea(idCrema, 2))))
                .andExpect(status().isCreated());
        long idVentaAnulada = idDe(mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta("TRANSFERENCIA", linea(idTalco, 1))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
        mockMvc.perform(post("/api/ventas/" + idVentaAnulada + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Producto vencido\"}"))
                .andExpect(status().isOk());

        // === Ingresos ===
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filtros.sedes.length()").value(1))
                .andExpect(jsonPath("$.filtros.sedes[0].codigo").value("AM"))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Cobrado')].valor").value(590.0))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Importe original')].valor").value(600.0))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Descuentos')].valor").value(10.0))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Pagos vigentes')].valor").value(4))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Anulados')].valor").value(1))
                // por-metodo (secciones[0]): un pago con YAPE, uno con PLIN y dos con EFECTIVO, en ese orden.
                .andExpect(jsonPath("$.secciones[0].clave").value("por-metodo"))
                .andExpect(jsonPath("$.secciones[0].filas.length()").value(3))
                .andExpect(jsonPath("$.secciones[0].filas[2].metodo").value("Efectivo"))
                .andExpect(jsonPath("$.secciones[0].filas[2].pagos").value(2))
                .andExpect(jsonPath("$.secciones[0].filas[2].monto").value(90.0))
                .andExpect(jsonPath("$.secciones[0].totales.monto").value(590.0))
                // por-tipo (secciones[1]): Venta, Atención y Anticipo, en ese orden.
                .andExpect(jsonPath("$.secciones[1].clave").value("por-tipo"))
                .andExpect(jsonPath("$.secciones[1].filas[1].concepto").value("Atención"))
                .andExpect(jsonPath("$.secciones[1].filas[1].importeOriginal").value(60.0))
                .andExpect(jsonPath("$.secciones[1].filas[1].descuento").value(10.0))
                .andExpect(jsonPath("$.secciones[1].filas[1].monto").value(50.0))
                .andExpect(jsonPath("$.secciones[1].filas[2].concepto").value("Anticipo"))
                .andExpect(jsonPath("$.secciones[1].filas[2].pagos").value(2))
                .andExpect(jsonPath("$.secciones[1].filas[2].monto").value(500.0))
                // anulados (secciones[2]): la venta anulada.
                .andExpect(jsonPath("$.secciones[2].clave").value("anulados"))
                .andExpect(jsonPath("$.secciones[2].filas.length()").value(1))
                .andExpect(jsonPath("$.secciones[2].filas[0].monto").value(15.0))
                .andExpect(jsonPath("$.secciones[2].filas[0].motivo").value("Producto vencido"))
                .andExpect(jsonPath("$.serie.length()").value(1))
                .andExpect(jsonPath("$.serie[0].valor").value(590.0));

        // === Atenciones ===
        mockMvc.perform(get("/api/reportes/atenciones")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Atenciones')].valor").value(1))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Importe total')].valor").value(60.0))
                .andExpect(jsonPath("$.secciones[0].clave").value("por-especialista"))
                .andExpect(jsonPath("$.secciones[0].filas[0].especialista").value("Luis"))
                .andExpect(jsonPath("$.secciones[0].filas[0].especialidades").value("Biomecánica · Podología"))
                .andExpect(jsonPath("$.secciones[0].filas[0].atenciones").value(1))
                .andExpect(jsonPath("$.secciones[0].filas[0].importe").value(60.0))
                .andExpect(jsonPath("$.secciones[1].clave").value("por-procedimiento"))
                .andExpect(jsonPath("$.secciones[1].filas[0].procedimiento").value("Quiropodia reporte"))
                .andExpect(jsonPath("$.secciones[1].filas[0].veces").value(1));

        // === Citas ===
        mockMvc.perform(get("/api/reportes/citas")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Citas')].valor").value(4))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Atendidas')].valor").value(1))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'No asistieron')].valor").value(1))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Canceladas')].valor").value(1))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Pendientes')].valor").value(1))
                .andExpect(jsonPath("$.secciones[0].clave").value("por-estado"))
                .andExpect(jsonPath("$.secciones[0].filas.length()").value(4))
                .andExpect(jsonPath("$.secciones[0].totales.citas").value(4))
                .andExpect(jsonPath("$.secciones[1].clave").value("por-confirmacion"))
                // Las cuatro nacieron por confirmar (decision del 2026-12-14) y nadie llamo.
                .andExpect(jsonPath("$.secciones[1].filas.length()").value(1))
                .andExpect(jsonPath("$.secciones[1].filas[0].citas").value(4))
                .andExpect(jsonPath("$.secciones[2].clave").value("inasistencias"))
                .andExpect(jsonPath("$.secciones[2].filas[0].codigo").value(codigoPaciente))
                .andExpect(jsonPath("$.secciones[2].filas[0].inasistencias").value(1))
                .andExpect(jsonPath("$.secciones[2].filas[0].superaUmbral").value("No"));

        // === Ventas ===
        mockMvc.perform(get("/api/reportes/ventas")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Ventas vigentes')].valor").value(1))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Importe')].valor").value(40.0))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Anuladas')].valor").value(1))
                .andExpect(jsonPath("$.secciones[0].clave").value("por-producto"))
                .andExpect(jsonPath("$.secciones[0].filas[0].producto").value("Crema reportes"))
                .andExpect(jsonPath("$.secciones[0].filas[0].unidades").value(2))
                .andExpect(jsonPath("$.secciones[0].filas[0].importe").value(40.0))
                .andExpect(jsonPath("$.secciones[1].clave").value("anuladas"))
                .andExpect(jsonPath("$.secciones[1].filas[0].total").value(15.0))
                .andExpect(jsonPath("$.secciones[1].filas[0].motivo").value("Producto vencido"));

        // === Biomecanica ===
        mockMvc.perform(get("/api/reportes/biomecanica")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Citas')].valor").value(2))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Con anticipo vigente')].valor").value(2))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Atendidas')].valor").value(0))
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Pendientes')].valor").value(1))
                .andExpect(jsonPath(
                        "$.indicadores[?(@.etiqueta == 'Canceladas o no asistidas con anticipo vigente')].valor").value(1))
                .andExpect(jsonPath("$.secciones[0].filas.length()").value(2))
                .andExpect(jsonPath("$.secciones[0].filas[0].situacionPago").value("Anticipo vigente"))
                .andExpect(jsonPath("$.secciones[0].totales.monto").value(500.0));

        // Sede sin datos: vacio, no error.
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("idSede", String.valueOf(idKids))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA_OTRA_SEDE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores[?(@.etiqueta == 'Pagos vigentes')].valor").value(0));

        // Caja sin idSede: solo sus sedes.
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filtros.sedes.length()").value(1))
                .andExpect(jsonPath("$.filtros.sedes[0].codigo").value("AM"));

        // Administrador sin idSede: todas.
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filtros.sedes.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        // Descargas: CSV con BOM y PDF de verdad.
        String csv = mockMvc.perform(get("/api/reportes/ingresos/csv")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, startsWith("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("reporte-ingresos-" + hoy + "-" + hoy + ".csv")))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Ingresos;");
        assertThat(csv).contains("Producto vencido");

        byte[] pdf = mockMvc.perform(get("/api/reportes/ingresos/pdf")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("reporte-ingresos-" + hoy + "-" + hoy + ".pdf")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    @Test
    void recepcionNoVeLosReportesYCajaDeOtraSedeNoAccedeConIdSedeAjeno() throws Exception {
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(RECEPCION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));

        mockMvc.perform(get("/api/reportes/citas")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(CAJA_OTRA_SEDE)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
    }

    @Test
    void unRangoInvalidoYUnNombreDesconocidoResponden400Y404() throws Exception {
        String caja = autorizacion(CAJA);
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.minusDays(1).toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("reporte_rango_invalido"));
        mockMvc.perform(get("/api/reportes/ingresos")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.minusDays(400).toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("reporte_rango_invalido"));
        mockMvc.perform(get("/api/reportes/no-existe")
                        .param("idSede", String.valueOf(idAmerica))
                        .param("desde", hoy.toString())
                        .param("hasta", hoy.toString())
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("reporte_no_encontrado"));
    }

    // --- Utilidades ---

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

    private long idDelProductoCreado(String nombre, String unidad, String precio) throws Exception {
        return idDe(mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"" + nombre + "\", \"unidad\": \"" + unidad + "\", \"uso\": \"VENTA\", \"precioVenta\": "
                                + precio + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private void registrarAtencion(String autorizacion, long idCita, long idProcedimiento) throws Exception {
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idProcedimiento + "]}"))
                .andExpect(status().isOk());
    }

    private long idDeLaCitaCreada(String autorizacion, LocalDate dia, String hora, Long idProcedimientoPrevisto) throws Exception {
        String inicio = dia + "T" + hora + "Z";
        return idDe(mockMvc.perform(post("/api/citas")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica + ", \"idEspecialista\": " + idPodologo
                                + ", \"idPaciente\": " + idPaciente + ", \"fechaHoraInicio\": \"" + inicio + "\""
                                + ", \"duracionMinutos\": 30"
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
