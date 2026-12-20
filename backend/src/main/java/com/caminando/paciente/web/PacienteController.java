package com.caminando.paciente.web;

import com.caminando.paciente.service.ServicioPaciente;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import java.net.URI;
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
 * API de pacientes (RF-05, RF-06; CU-05, CU-06, CU-21).
 *
 * <p>Matriz fija de permisos (RF-21, ADR-117): consultar (busqueda y ficha) lo
 * hacen los cuatro roles del sistema, Caja incluida; registrar y editar son
 * solo de Recepcion y Administracion.
 */
@RestController
@RequestMapping(PacienteController.RUTA_BASE)
public class PacienteController {

    public static final String RUTA_BASE = "/api/pacientes";

    private final ServicioPaciente pacientes;

    public PacienteController(ServicioPaciente pacientes) {
        this.pacientes = pacientes;
    }

    /** Alta de paciente. Exige acceso a la sede de registro (ADR-066). */
    @PostMapping
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public ResponseEntity<PacienteDetalle> registrar(
            @Valid @RequestBody SolicitudRegistrarPaciente solicitud) {
        PacienteDetalle creado = pacientes.registrar(solicitud);
        return ResponseEntity.created(URI.create(RUTA_BASE + "/" + creado.id())).body(creado);
    }

    /**
     * Busqueda y listado, sin restriccion de sede (ADR-066, ADR-069).
     *
     * <p>{@code idSedeRegistro} acota el listado a los registrados en esa
     * sede. Es un filtro que elige quien consulta, no una restriccion de
     * acceso: sin el, se ven los pacientes de todas las sedes.
     *
     * <p>{@code ordenUltimaCita} ("asc"/"desc") ordena por la ultima cita del
     * paciente (RB-18, ADR-033); es una bandera puntual para esta columna,
     * no un mecanismo de orden general.
     */
    @GetMapping
    @PreAuthorize(Permisos.CUALQUIER_ROL_DE_ATENCION)
    public PaginaPacientes buscar(
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Long idSedeRegistro,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano,
            @RequestParam(required = false) String ordenUltimaCita) {
        return pacientes.buscar(busqueda, idSedeRegistro, pagina, tamano, ordenUltimaCita);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.CUALQUIER_ROL_DE_ATENCION)
    public PacienteDetalle consultar(@PathVariable Long id) {
        return pacientes.consultar(id);
    }

    /** Edicion de los datos personales. El codigo y la sede no se modifican. */
    @PutMapping("/{id}")
    @PreAuthorize(Permisos.RECEPCION_O_ADMINISTRADOR)
    public PacienteDetalle actualizar(
            @PathVariable Long id, @Valid @RequestBody DatosPersonalesPaciente datos) {
        return pacientes.actualizar(id, datos);
    }

    /**
     * Marca de paciente problematico (reunion con el cliente del 2026-09-04):
     * solo Administracion la pone y la quita; todos la ven en el detalle.
     */
    @PutMapping("/{id}/problematico")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public PacienteDetalle marcarProblematico(
            @PathVariable Long id, @Valid @RequestBody SolicitudMarcarProblematico solicitud) {
        return pacientes.marcarProblematico(id, solicitud);
    }
}
