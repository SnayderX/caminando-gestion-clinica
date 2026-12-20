package com.caminando.cita.web;

import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.service.ServicioAvisos;
import com.caminando.cita.service.ServicioCita;
import com.caminando.cita.service.ServicioPagoCita;
import com.caminando.security.Permisos;
import com.caminando.venta.web.VentaDetalle;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de citas (RF-07 a RF-09; CU-07 a CU-09).
 *
 * <p>Matriz fija de permisos (RF-21, ADR-117): crear, modificar, cancelar,
 * reprogramar, confirmar, registrar inasistencia y cobrar o anular el pago son
 * de Recepcion y Administracion (RB-25); la agenda y el detalle de una cita se
 * consultan con cualquiera de los cuatro roles, Caja incluida, en solo
 * lectura.
 */
@RestController
@RequestMapping(CitaController.RUTA_BASE)
public class CitaController {

    public static final String RUTA_BASE = "/api/citas";

    private final ServicioCita citas;
    private final ServicioAvisos avisos;
    private final ServicioPagoCita cobros;

    public CitaController(ServicioCita citas, ServicioAvisos avisos, ServicioPagoCita cobros) {
        this.citas = citas;
        this.avisos = avisos;
        this.cobros = cobros;
    }

    /** Alta de cita. Sin paciente queda DISPONIBLE; con paciente, PENDIENTE directamente. */
    @PostMapping
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public ResponseEntity<CitaDetalle> crear(@Valid @RequestBody SolicitudCrearCita solicitud) {
        CitaDetalle creada = citas.crear(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creada.id())).body(creada);
    }

    /** Agenda de una sede, con filtros opcionales (RB-07, RB-25). */
    @GetMapping
    @PreAuthorize(Permisos.CUALQUIER_ROL_DE_ATENCION)
    public PaginaCitas buscarPorSede(
            @RequestParam Long idSede,
            @RequestParam(required = false) Long idEspecialista,
            @RequestParam(required = false) Long idPaciente,
            @RequestParam(required = false) EstadoCita estado,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return citas.buscarPorSede(idSede, idEspecialista, idPaciente, estado, desde, hasta, pagina, tamano);
    }

    /** Citas propias del especialista autenticado (RB-25, ADR-041). */
    @GetMapping("/mias")
    public PaginaCitas buscarPropias(
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return citas.buscarPropias(desde, hasta, pagina, tamano);
    }

    /**
     * Agenda de un especialista en todas sus sedes (RB-05), para reprogramar
     * sin agendarle encima (reunion con el cliente del 2026-09-04). Es una
     * herramienta de quien gestiona la agenda (RB-25); el servicio recorta el
     * paciente de las sedes a las que el usuario no tiene acceso.
     */
    @GetMapping("/agenda-especialista")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public AgendaEspecialista agendaDelEspecialista(
            @RequestParam Long idEspecialista, @RequestParam Instant desde, @RequestParam Instant hasta) {
        return citas.agendaDelEspecialista(idEspecialista, desde, hasta);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.CUALQUIER_ROL_DE_ATENCION)
    public CitaDetalle consultar(@PathVariable Long id) {
        return citas.consultar(id);
    }

    /**
     * Recuento de citas de hoy por estado (RB-09), para los indicadores de
     * Inicio: combinado entre las sedes del usuario (RB-04; todas si es
     * Administrador, ADR-055).
     */
    @GetMapping("/resumen-del-dia")
    public ResumenCitasDelDia resumenDelDia(
            @RequestParam(required = false) Long idSede,
            @RequestParam Instant desde, @RequestParam Instant hasta) {
        return citas.resumenDelDia(idSede, desde, hasta);
    }

    /** Igual que {@link #resumenDelDia}, pero de las citas propias del especialista (RB-25, ADR-041). */
    @GetMapping("/mias/resumen-del-dia")
    public ResumenCitasDelDia resumenPropioDelDia(
            @RequestParam Instant desde, @RequestParam Instant hasta) {
        return citas.resumenPropioDelDia(desde, hasta);
    }

    /**
     * Avisos sobre los pacientes con cita hoy en la sede (RB-13): inasistencias
     * recurrentes y ausencia de documentos en la historia clinica. El umbral
     * de inasistencias lo fija el Administrador en Parametros (ADR-112).
     */
    @GetMapping("/avisos-del-dia")
    public AvisosDelDia avisosDelDia(
            @RequestParam Long idSede, @RequestParam Instant desde, @RequestParam Instant hasta) {
        return avisos.avisosDelDia(idSede, desde, hasta);
    }

    /** Modificacion o reprogramacion (RF-09; CU-08). Solo si esta DISPONIBLE o PENDIENTE (RB-10). */
    @PutMapping("/{id}")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle modificar(@PathVariable Long id, @Valid @RequestBody SolicitudModificarCita solicitud) {
        return citas.modificar(id, solicitud);
    }

    /**
     * Corre un bloque de citas de un especialista X minutos desde una hora
     * (reunion con el cliente del 2026-10-08, ADR-124). Todas o ninguna.
     */
    @PutMapping("/correr")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public List<CitaResumen> correr(@Valid @RequestBody SolicitudCorrerCitas solicitud) {
        return citas.correr(solicitud);
    }

    /** Historial de cambios de la cita con su motivo (ADR-124); lo ve quien ve la cita. */
    @GetMapping("/{id}/historial")
    @PreAuthorize(Permisos.CUALQUIER_ROL_DE_ATENCION)
    public List<CitaCambioResumen> historial(@PathVariable Long id) {
        return citas.historial(id);
    }

    /** Asigna paciente a una franja DISPONIBLE, que pasa a PENDIENTE. */
    @PutMapping("/{id}/asignar")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle asignarPaciente(
            @PathVariable Long id, @Valid @RequestBody SolicitudAsignarPaciente solicitud) {
        return citas.asignarPaciente(id, solicitud);
    }

    /**
     * Resultado de la llamada al paciente (reunion con el cliente del
     * 2026-09-04): CONFIRMADO o NO_CONFIRMADO, a mano. Solo informa; la cita
     * se atiende igual.
     */
    @PutMapping("/{id}/confirmacion")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle registrarConfirmacion(
            @PathVariable Long id, @Valid @RequestBody SolicitudConfirmarCita solicitud) {
        return citas.registrarConfirmacion(id, solicitud);
    }

    @PutMapping("/{id}/cancelar")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle cancelar(@PathVariable Long id) {
        return citas.cancelar(id);
    }

    /**
     * Cobro de la cita (RF-17; decisiones del equipo del 2026-09-13, ADR-114):
     * la atencion registrada o el anticipo de Biomecanica, con descuento
     * opcional y motivo. Recepcion y Administracion, en la sede de la cita;
     * Caja solo consulta.
     */
    @PostMapping("/{id}/pago")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public ResponseEntity<CitaDetalle> cobrar(
            @PathVariable Long id, @Valid @RequestBody SolicitudRegistrarPagoCita solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cobros.cobrar(id, solicitud));
    }

    /** Anula el pago de la cita con motivo (una sola vez); la cita queda cobrable de nuevo. */
    @PutMapping("/{id}/pago/anular")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle anularPago(@PathVariable Long id, @Valid @RequestBody SolicitudAnularPagoCita solicitud) {
        return cobros.anularPago(id, solicitud);
    }

    /** Productos cobrados junto con la atencion (2026-12-16), vigentes. Caja tambien los consulta. */
    @GetMapping("/{id}/pago/productos")
    @PreAuthorize(Permisos.RECEPCION_CAJA_O_ADMINISTRADOR)
    public List<VentaDetalle> productosCobrados(@PathVariable Long id) {
        return cobros.productosCobrados(id);
    }

    /** Inasistencia (RF-12; CU-11, RB-11, RB-12). */
    /** «Terminar ahora» (ADR-122): el fin pasa al minuto actual y el resto de la franja queda libre. */
    @PutMapping("/{id}/terminar")
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle terminar(@PathVariable Long id) {
        return citas.terminar(id);
    }

    /** «En consulta» manual (pedido de la clinica del 2026-12-14). */
    @PutMapping("/{id}/en-consulta")
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle pasarAConsulta(@PathVariable Long id) {
        return citas.pasarAConsulta(id);
    }

    @PutMapping("/{id}/en-consulta/quitar")
    @PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle quitarDeConsulta(@PathVariable Long id) {
        return citas.quitarDeConsulta(id);
    }

    @PutMapping("/{id}/no-asistio")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle marcarNoAsistio(@PathVariable Long id, @RequestBody(required = false) SolicitudNoAsistio solicitud) {
        return citas.marcarNoAsistio(id, solicitud == null ? new SolicitudNoAsistio(null) : solicitud);
    }

    /** Deshace un «No asistio» marcado por error, solo el mismo dia de la cita (decision del 2026-12-14). */
    @PutMapping("/{id}/no-asistio/deshacer")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public CitaDetalle deshacerNoAsistio(@PathVariable Long id) {
        return citas.deshacerNoAsistio(id);
    }
}
