package com.caminando.venta;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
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
 * Venta de productos y pago minimo de Fase 2 (ADR-097; RF-17 acotado, RF-27,
 * CU-15, CU-21; RB-26, RB-31): Recepcion vende en su sede con precio de
 * catalogo congelado y pago por el total, el stock se descuenta; solo se
 * vende lo vendible; Caja consulta pero no registra; anular exige motivo,
 * devuelve el stock y no se repite.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class VentaIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.venta";
    private static final String RECEPCION = "recepcion.venta";
    private static final String RECEPCION_OTRA_SEDE = "recepcion.otra.venta";
    private static final String CAJA = "caja.venta";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long idAmerica;
    private Long idOtraSede;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();
        Sede otra = sedes.findAll().stream().filter(sede -> !sede.getId().equals(idAmerica)).findFirst().orElseThrow();
        idOtraSede = otra.getId();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.setNombres("Admin");
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario recepcionOtra = new Usuario(RECEPCION_OTRA_SEDE, passwordEncoder.encode(CONTRASENA), true);
        recepcionOtra.setNombres("Elena");
        recepcionOtra.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcionOtra.getSedes().add(otra);
        usuarios.save(recepcionOtra);

        Usuario caja = new Usuario(CAJA, passwordEncoder.encode(CONTRASENA), true);
        caja.setNombres("Carla");
        caja.getRoles().add(roles.findByNombre(RolSistema.CAJA.nombre()).orElseThrow());
        caja.getSedes().add(america);
        usuarios.save(caja);
    }

    @Test
    void recepcionVendeConPrecioCongeladoYElStockSeDescuenta() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        String caja = autorizacion(CAJA);
        long idCrema = idDelProductoCreado("Crema hidratante", "frasco", "VENTA", "35.50");
        long idTalco = idDelProductoCreado("Talco", "frasco", "AMBOS", "12");
        long idPaciente = idDelPacienteCreado(recepcion);
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idCrema, 5, "Compra")))
                .andExpect(status().isCreated());

        // La crema repetida se agrupa; el talco se vende sin stock y queda en negativo.
        String cuerpo = mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, idPaciente, "YAPE",
                                linea(idCrema, 1), linea(idTalco, 2), linea(idCrema, 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sede.id").value(idAmerica))
                .andExpect(jsonPath("$.paciente.id").value(idPaciente))
                .andExpect(jsonPath("$.estado").value("REGISTRADO"))
                .andExpect(jsonPath("$.total").value(95.0))
                .andExpect(jsonPath("$.lineas.length()").value(2))
                .andExpect(jsonPath("$.lineas[?(@.producto.id == " + idCrema + ")].cantidad").value(2))
                .andExpect(jsonPath("$.lineas[?(@.producto.id == " + idCrema + ")].precioUnitario").value(35.5))
                .andExpect(jsonPath("$.lineas[?(@.producto.id == " + idCrema + ")].importe").value(71.0))
                .andExpect(jsonPath("$.pago.metodo").value("YAPE"))
                .andExpect(jsonPath("$.pago.monto").value(95.0))
                .andExpect(jsonPath("$.pago.estado").value("REGISTRADO"))
                .andExpect(jsonPath("$.pago.registradoPor").value("Rocío"))
                .andExpect(jsonPath("$.pago.anuladoEn").isEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long idVenta = idDe(cuerpo);

        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idCrema + ")].cantidad").value(3))
                .andExpect(jsonPath("$[?(@.producto.id == " + idTalco + ")].cantidad").value(-2));
        mockMvc.perform(get("/api/inventario/movimientos?idSede=" + idAmerica + "&idProducto=" + idCrema)
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$.contenido[0].tipo").value("VENTA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-2))
                .andExpect(jsonPath("$.contenido[0].idVenta").value(idVenta));

        // Subir el precio del catalogo no cambia lo que se vendio (RB-31).
        mockMvc.perform(put("/api/productos/" + idCrema)
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Crema hidratante\", \"unidad\": \"frasco\", \"uso\": \"VENTA\", \"precioVenta\": 40}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/ventas/" + idVenta).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(95.0))
                .andExpect(jsonPath("$.lineas[?(@.producto.id == " + idCrema + ")].precioUnitario").value(35.5));

        // El listado de la sede lo ve Caja (solo consulta) y se acota por paciente.
        mockMvc.perform(get("/api/ventas?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(idVenta))
                .andExpect(jsonPath("$.contenido[0].cantidadProductos").value(2))
                .andExpect(jsonPath("$.contenido[0].metodoPago").value("YAPE"))
                .andExpect(jsonPath("$.contenido[0].paciente.id").value(idPaciente));
        mockMvc.perform(get("/api/ventas?idSede=" + idAmerica + "&idPaciente=" + (idPaciente + 1000))
                        .header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(jsonPath("$.totalElementos").value(0));

        // Una venta sin ficha.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, "EFECTIVO", linea(idCrema, 1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paciente").isEmpty())
                .andExpect(jsonPath("$.total").value(40.0));
    }

    @Test
    void soloSeVendeLoVendibleYSoloQuienRegistraDentroDeSuSede() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        String recepcionOtra = autorizacion(RECEPCION_OTRA_SEDE);
        String caja = autorizacion(CAJA);
        long idCrema = idDelProductoCreado("Crema de venta", "frasco", "VENTA", "20");
        long idGuantes = idDelProductoCreado("Guantes", "par", "INSUMO", null);

        // Un insumo puro no se vende.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, "PLIN", linea(idGuantes, 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("venta_invalida"));

        // Ni un producto desactivado.
        mockMvc.perform(put("/api/productos/" + idCrema + "/desactivar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, "PLIN", linea(idCrema, 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("venta_invalida"));
        mockMvc.perform(put("/api/productos/" + idCrema + "/activar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk());

        // Sin lineas, sin metodo o con cantidad cero: solicitud invalida.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSede\": " + idAmerica + ", \"lineas\": [], \"metodoPago\": \"PLIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, null, linea(idCrema, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));

        // Un paciente que no existe.
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, 999_999L, "PLIN", linea(idCrema, 1))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("paciente_no_encontrado"));

        // Recepcion de otra sede no vende ni consulta en America (RB-04); Caja no registra (punto D).
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcionOtra)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, "PLIN", linea(idCrema, 1))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
        mockMvc.perform(get("/api/ventas?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, recepcionOtra))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, "PLIN", linea(idCrema, 1))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));

        // El Administrador vende en cualquier sede (ADR-055).
        mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idOtraSede, null, "TARJETA_CREDITO", linea(idCrema, 3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(60.0));

        mockMvc.perform(get("/api/ventas/999999").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("venta_no_encontrada"));
    }

    @Test
    void anularUnaVentaExigeMotivoDevuelveElStockYNoSeRepite() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        String recepcionOtra = autorizacion(RECEPCION_OTRA_SEDE);
        String caja = autorizacion(CAJA);
        long idCrema = idDelProductoCreado("Crema anulable", "frasco", "VENTA", "10");
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idCrema, 5, "Compra")))
                .andExpect(status().isCreated());
        long idVenta = idDe(mockMvc.perform(post("/api/ventas")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venta(idAmerica, null, "EFECTIVO", linea(idCrema, 2))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());

        // Sin motivo no se anula; Caja y otra sede tampoco.
        mockMvc.perform(post("/api/ventas/" + idVenta + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));
        mockMvc.perform(post("/api/ventas/" + idVenta + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, caja)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se equivocó\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_denegado"));
        mockMvc.perform(post("/api/ventas/" + idVenta + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcionOtra)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Se equivocó\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("acceso_sede_denegado"));

        mockMvc.perform(post("/api/ventas/" + idVenta + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"El cliente devolvió el producto\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADO"))
                .andExpect(jsonPath("$.pago.estado").value("ANULADO"))
                .andExpect(jsonPath("$.pago.anuladoPor").value("Rocío"))
                .andExpect(jsonPath("$.pago.anuladoEn").isNotEmpty())
                .andExpect(jsonPath("$.pago.motivoAnulacion").value("El cliente devolvió el producto"))
                .andExpect(jsonPath("$.total").value(20.0));

        // El stock vuelve con su propio movimiento y la venta sigue en el listado, anulada.
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idCrema + ")].cantidad").value(5));
        mockMvc.perform(get("/api/inventario/movimientos?idSede=" + idAmerica + "&idProducto=" + idCrema)
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$.contenido[0].tipo").value("ANULACION_VENTA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(2))
                .andExpect(jsonPath("$.contenido[0].idVenta").value(idVenta))
                .andExpect(jsonPath("$.contenido[1].tipo").value("VENTA"));
        mockMvc.perform(get("/api/ventas?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, caja))
                .andExpect(jsonPath("$.contenido[0].id").value(idVenta))
                .andExpect(jsonPath("$.contenido[0].estado").value("ANULADO"));

        // Una segunda anulacion no devuelve el stock dos veces.
        mockMvc.perform(post("/api/ventas/" + idVenta + "/anular")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Otra vez\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("pago_ya_anulado"));
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idCrema + ")].cantidad").value(5));
    }

    // --- Utilidades ---

    private static String venta(long idSede, Long idPaciente, String metodo, String... lineas) {
        return "{\"idSede\": " + idSede
                + ", \"idPaciente\": " + idPaciente
                + ", \"lineas\": [" + String.join(", ", lineas) + "]"
                + ", \"metodoPago\": " + (metodo == null ? "null" : "\"" + metodo + "\"") + "}";
    }

    private static String linea(long idProducto, int cantidad) {
        return "{\"idProducto\": " + idProducto + ", \"cantidad\": " + cantidad + "}";
    }

    private static String movimiento(String tipo, long idSede, long idProducto, int cantidad, String motivo) {
        return "{\"tipo\": \"" + tipo + "\", \"idSede\": " + idSede + ", \"idProducto\": " + idProducto
                + ", \"cantidad\": " + cantidad + ", \"motivo\": \"" + motivo + "\"}";
    }

    private static long idDe(String cuerpo) {
        return Long.parseLong(cuerpo.replaceAll("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private long idDelProductoCreado(String nombre, String unidad, String uso, String precio) throws Exception {
        return idDe(mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion(ADMINISTRADOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"" + nombre + "\", \"unidad\": \"" + unidad + "\", \"uso\": \"" + uso + "\""
                                + (precio == null ? "" : ", \"precioVenta\": " + precio) + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private long idDelPacienteCreado(String autorizacion) throws Exception {
        return idDe(mockMvc.perform(post("/api/pacientes")
                        .header(HttpHeaders.AUTHORIZATION, autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSedeRegistro\": " + idAmerica + "}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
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
