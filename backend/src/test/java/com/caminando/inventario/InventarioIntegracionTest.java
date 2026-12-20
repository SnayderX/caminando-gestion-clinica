package com.caminando.inventario;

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
 * Inventario de Fase 2 (ADR-097, ADR-102; RF-26, CU-20; RB-28 a RB-31):
 * catalogo, minimos por sede, movimientos manuales y traslados, todo del
 * Administrador (Recepcion no ve el inventario desde la reunion con el
 * cliente del 2026-09-04); consumo automatico desde la atencion (con negativo
 * permitido y correccion por diferencia) y aviso de stock bajo minimo, que
 * tampoco llega a Recepcion.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import(PostgresTestcontainerConfig.class)
class InventarioIntegracionTest {

    private static final String CONTRASENA = "contrasena-de-prueba-1";
    private static final String ADMINISTRADOR = "administrador.inventario";
    private static final String RECEPCION = "recepcion.inventario";
    private static final String PODOLOGO = "podologo.inventario";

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

    private Long idAmerica;
    private Long idOtraSede;
    private Long idPodologo;

    @BeforeEach
    void prepararDatos() {
        Sede america = sedes.findByCodigo("AM").orElseThrow();
        idAmerica = america.getId();
        Sede otra = sedes.findAll().stream().filter(sede -> !sede.getId().equals(idAmerica)).findFirst().orElseThrow();
        idOtraSede = otra.getId();
        Especialidad podologia = especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals("Podología"))
                .findFirst()
                .orElseThrow();

        Usuario administrador = new Usuario(ADMINISTRADOR, passwordEncoder.encode(CONTRASENA), true);
        administrador.setNombres("Admin");
        administrador.getRoles().add(roles.findByNombre(RolSistema.ADMINISTRADOR.nombre()).orElseThrow());
        usuarios.save(administrador);

        Usuario recepcion = new Usuario(RECEPCION, passwordEncoder.encode(CONTRASENA), true);
        recepcion.setNombres("Rocío");
        recepcion.getRoles().add(roles.findByNombre(RolSistema.RECEPCION.nombre()).orElseThrow());
        recepcion.getSedes().add(america);
        usuarios.save(recepcion);

        Usuario cuenta = new Usuario(PODOLOGO, passwordEncoder.encode(CONTRASENA), true);
        cuenta.setNombres("Luis");
        cuenta.getRoles().add(roles.findByNombre(RolSistema.ESPECIALISTA.nombre()).orElseThrow());
        usuarios.save(cuenta);
        Especialista podologo = new Especialista(cuenta);
        podologo.getSedes().add(america);
        podologo.getEspecialidades().add(podologia);
        idPodologo = especialistas.save(podologo).getId();
    }

    @Test
    void elAdministradorGestionaElCatalogoYLosMinimosPorSede() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);

        // Un producto que se vende necesita precio; un insumo puro no se cobra (ADR-104).
        mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Crema hidratante\", \"unidad\": \"frasco\", \"uso\": \"AMBOS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("producto_invalido"));
        long idGuantes = idDe(mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Guantes de nitrilo\", \"unidad\": \"par\", \"uso\": \"INSUMO\", \"precioVenta\": 3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uso").value("INSUMO"))
                // Un insumo puro no lleva precio aunque venga en la solicitud.
                .andExpect(jsonPath("$.precioVenta").doesNotExist())
                .andExpect(jsonPath("$.existencias.length()").value((int) sedes.count()))
                .andExpect(jsonPath("$.existencias[0].cantidad").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString());

        // Recepcion no gestiona el catalogo, pero si lo lista.
        mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Otro\", \"unidad\": \"unidad\", \"uso\": \"INSUMO\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/productos").header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + idGuantes + ")].nombre").value("Guantes de nitrilo"));

        // Minimos por sede (RB-30).
        mockMvc.perform(put("/api/productos/" + idGuantes + "/minimos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minimos\": [{\"idSede\": " + idAmerica + ", \"stockMinimo\": 5}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existencias[?(@.sede.id == " + idAmerica + ")].stockMinimo").value(5));

        // Desactivar lo saca del listado por defecto, no del catalogo.
        mockMvc.perform(put("/api/productos/" + idGuantes + "/desactivar").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        mockMvc.perform(get("/api/productos").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.id == " + idGuantes + ")]").isEmpty());
        mockMvc.perform(get("/api/productos?incluirInactivos=true").header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.id == " + idGuantes + ")].activo").value(false));

        // El nombre es unico. Va al final: el indice fallido deja la sesion de la
        // prueba (transaccion compartida) sin poder consultar mas.
        mockMvc.perform(post("/api/productos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Guantes de nitrilo\", \"unidad\": \"caja\", \"uso\": \"INSUMO\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("producto_duplicado"));
    }

    @Test
    void elAdministradorRegistraEntradasSalidasAjustesYTraslados() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        long idProducto = idDelProductoCreado("Algodón", "paquete", "INSUMO", null);

        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idProducto, 10, "Compra semanal")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(10))
                .andExpect(jsonPath("$.cantidadResultante").value(10))
                .andExpect(jsonPath("$.registradoPor").value("Admin"));
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("SALIDA", idAmerica, idProducto, 3, "Rotos")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(-3))
                .andExpect(jsonPath("$.cantidadResultante").value(7));

        // El ajuste recibe lo contado y registra la diferencia.
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("AJUSTE", idAmerica, idProducto, 5, "Conteo de fin de mes")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(-2))
                .andExpect(jsonPath("$.cantidadResultante").value(5));
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("AJUSTE", idAmerica, idProducto, 5, "Sin cambios")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("movimiento_invalido"));
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idProducto, 0, "Nada")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("movimiento_invalido"));
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("CONSUMO_ATENCION", idAmerica, idProducto, 1, "A mano")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("movimiento_invalido"));
        // Sin motivo no hay movimiento.
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idProducto, 1, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("solicitud_invalida"));

        // Traslado: resta aqui, suma alla, en una operacion (RB-29).
        mockMvc.perform(post("/api/inventario/traslados")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idProducto\": " + idProducto + ", \"idSedeOrigen\": " + idAmerica
                                + ", \"idSedeDestino\": " + idOtraSede + ", \"cantidad\": 2, \"motivo\": \"Refuerzo\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salida.tipo").value("TRASLADO_SALIDA"))
                .andExpect(jsonPath("$.salida.cantidadResultante").value(3))
                .andExpect(jsonPath("$.salida.sedeContraparte.id").value(idOtraSede))
                .andExpect(jsonPath("$.entrada.tipo").value("TRASLADO_ENTRADA"))
                .andExpect(jsonPath("$.entrada.cantidadResultante").value(2));
        mockMvc.perform(post("/api/inventario/traslados")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idProducto\": " + idProducto + ", \"idSedeOrigen\": " + idAmerica
                                + ", \"idSedeDestino\": " + idAmerica + ", \"cantidad\": 1, \"motivo\": \"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("movimiento_invalido"));

        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.producto.id == " + idProducto + ")].cantidad").value(3));
        mockMvc.perform(get("/api/inventario/movimientos?idSede=" + idAmerica + "&idProducto=" + idProducto)
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(4))
                .andExpect(jsonPath("$.contenido[0].tipo").value("TRASLADO_SALIDA"));
        // Y acotado ademas por tipo, solo el traslado.
        mockMvc.perform(get("/api/inventario/movimientos?idSede=" + idAmerica + "&idProducto=" + idProducto
                                + "&tipo=TRASLADO_SALIDA")
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].tipo").value("TRASLADO_SALIDA"));

        // El traslado llego a la otra sede.
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idOtraSede).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.producto.id == " + idProducto + ")].cantidad").value(2));
    }

    @Test
    void recepcionNoVeNiTocaElInventarioNiEnSuPropiaSede() throws Exception {
        String recepcion = autorizacion(RECEPCION);
        long idProducto = idDelProductoCreado("Vendas", "rollo", "INSUMO", null);

        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventario/movimientos?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idProducto, 1, "Compra")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventario/traslados")
                        .header(HttpHeaders.AUTHORIZATION, recepcion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idProducto\": " + idProducto + ", \"idSedeOrigen\": " + idAmerica
                                + ", \"idSedeDestino\": " + idOtraSede + ", \"cantidad\": 1, \"motivo\": \"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void laAtencionConsumeLosInsumosYElStockBajoMinimoAvisa() throws Exception {
        String administrador = autorizacion(ADMINISTRADOR);
        String recepcion = autorizacion(RECEPCION);
        String podologo = autorizacion(PODOLOGO);
        long idGuantes = idDelProductoCreado("Guantes", "par", "INSUMO", null);
        long idCrema = idDelProductoCreado("Crema de venta", "frasco", "VENTA", "25.00");
        mockMvc.perform(put("/api/productos/" + idGuantes + "/minimos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minimos\": [{\"idSede\": " + idAmerica + ", \"stockMinimo\": 5}]}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/inventario/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movimiento("ENTRADA", idAmerica, idGuantes, 6, "Compra")))
                .andExpect(status().isCreated());

        // El procedimiento declara sus insumos (RB-28); uno solo de venta no vale.
        mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Con crema\", \"idsEspecialidades\": [" + idPodologia() + "]"
                                + ", \"insumos\": [{\"idProducto\": " + idCrema + ", \"cantidad\": 1}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("producto_no_aplicable"));
        long idQuiropodia = idDe(mockMvc.perform(post("/api/procedimientos")
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Quiropodia\", \"idsEspecialidades\": [" + idPodologia() + "]"
                                + ", \"precioReferencia\": 60"
                                + ", \"insumos\": [{\"idProducto\": " + idGuantes + ", \"cantidad\": 2}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.insumos[0].producto.nombre").value("Guantes"))
                .andExpect(jsonPath("$.insumos[0].cantidad").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString());

        // La atencion consume lo ajustado por el especialista y descuenta de la sede de la cita.
        long idPaciente = idDelPacienteCreado(recepcion);
        long idCita = idDeLaCitaCreada(recepcion, idPaciente, "2031-03-02T14:00:00Z");
        mockMvc.perform(post("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idQuiropodia + "], \"insumos\": [{\"idProducto\": "
                                + idGuantes + ", \"cantidad\": 3}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insumos[0].producto.nombre").value("Guantes"))
                .andExpect(jsonPath("$.insumos[0].cantidad").value(3))
                // Importe de la cita con el precio congelado del procedimiento (ADR-103); los insumos no se cobran (ADR-104).
                .andExpect(jsonPath("$.procedimientos[0].precio").value(60.0))
                .andExpect(jsonPath("$.importeTotal").value(60.0));

        // Cambiar el catalogo despues no toca lo congelado.
        mockMvc.perform(put("/api/procedimientos/" + idQuiropodia)
                        .header(HttpHeaders.AUTHORIZATION, administrador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Quiropodia\", \"idsEspecialidades\": [" + idPodologia() + "]"
                                + ", \"precioReferencia\": 90, \"insumos\": [{\"idProducto\": " + idGuantes + ", \"cantidad\": 2}]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/" + idCita + "/atencion").header(HttpHeaders.AUTHORIZATION, podologo))
                .andExpect(jsonPath("$.importeTotal").value(60.0));
        mockMvc.perform(get("/api/pacientes/" + idPaciente + "/historia-clinica")
                        .header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(jsonPath("$.atenciones[0].importeTotal").value(60.0));
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idGuantes + ")].cantidad").value(3))
                .andExpect(jsonPath("$[?(@.producto.id == " + idGuantes + ")].bajoMinimo").value(true));

        // Por debajo del minimo aparece en los avisos de la sede (RB-30), junto a los de RB-13,
        // pero solo para el Administrador: Recepcion no ve el inventario.
        String avisos = "/api/citas/avisos-del-dia?idSede=" + idAmerica
                + "&desde=2026-03-02T00:00:00Z&hasta=2026-03-03T00:00:00Z";
        mockMvc.perform(get(avisos).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockBajoMinimo[0].producto.nombre").value("Guantes"))
                .andExpect(jsonPath("$.stockBajoMinimo[0].cantidad").value(3))
                .andExpect(jsonPath("$.stockBajoMinimo[0].stockMinimo").value(5));
        mockMvc.perform(get(avisos).header(HttpHeaders.AUTHORIZATION, recepcion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockBajoMinimo").isEmpty());

        // Corregir la atencion mueve solo la diferencia: de 3 a 1 devuelve 2.
        mockMvc.perform(put("/api/citas/" + idCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idsProcedimientos\": [" + idQuiropodia + "], \"insumos\": [{\"idProducto\": "
                                + idGuantes + ", \"cantidad\": 1}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insumos[0].cantidad").value(1));
        mockMvc.perform(get("/api/inventario/movimientos?idSede=" + idAmerica + "&idProducto=" + idGuantes)
                        .header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$.contenido[0].tipo").value("CONSUMO_ATENCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(2))
                .andExpect(jsonPath("$.contenido[0].cantidadResultante").value(5))
                .andExpect(jsonPath("$.contenido[0].idCita").value(idCita))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(-3));

        // Sin stock suficiente la atencion se registra igual y la existencia queda en negativo.
        long otraCita = idDeLaCitaCreada(recepcion, idPaciente, "2031-03-09T14:00:00Z");
        mockMvc.perform(post("/api/citas/" + otraCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"insumos\": [{\"idProducto\": " + idGuantes + ", \"cantidad\": 9}]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/inventario/existencias?idSede=" + idAmerica).header(HttpHeaders.AUTHORIZATION, administrador))
                .andExpect(jsonPath("$[?(@.producto.id == " + idGuantes + ")].cantidad").value(-4));

        // Un producto solo de venta no se consume en la atencion.
        long terceraCita = idDeLaCitaCreada(recepcion, idPaciente, "2031-03-16T14:00:00Z");
        mockMvc.perform(post("/api/citas/" + terceraCita + "/atencion")
                        .header(HttpHeaders.AUTHORIZATION, podologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"insumos\": [{\"idProducto\": " + idCrema + ", \"cantidad\": 1}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("producto_no_aplicable"));
    }

    // --- Utilidades ---

    private static String movimiento(String tipo, long idSede, long idProducto, int cantidad, String motivo) {
        return "{\"tipo\": \"" + tipo + "\", \"idSede\": " + idSede + ", \"idProducto\": " + idProducto
                + ", \"cantidad\": " + cantidad + ", \"motivo\": \"" + motivo + "\"}";
    }

    private Long idPodologia() {
        return especialidades.findAll().stream()
                .filter(especialidad -> especialidad.getNombre().equals("Podología"))
                .findFirst()
                .orElseThrow()
                .getId();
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

    private long idDeLaCitaCreada(String autorizacion, long idPaciente, String fechaHoraInicio) throws Exception {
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
