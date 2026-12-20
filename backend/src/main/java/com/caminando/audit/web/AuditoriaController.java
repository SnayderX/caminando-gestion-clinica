package com.caminando.audit.web;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.security.Permisos;
import java.time.Instant;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consulta del registro de auditoria (RF-22, CU-20; ADR-109). Solo lectura y
 * solo para el Administrador: el registro es evidencia de lo que hizo cada
 * cuenta, y quien la gestiona es quien lo revisa (RB-17). No hay escritura por
 * la API: el registro lo escriben los propios modulos dentro de su
 * transaccion (ADR-082).
 */
@RestController
@RequestMapping(AuditoriaController.RUTA_BASE)
public class AuditoriaController {

    public static final String RUTA_BASE = "/api/auditoria";

    private final ServicioAuditoria servicio;

    public AuditoriaController(ServicioAuditoria servicio) {
        this.servicio = servicio;
    }

    /**
     * Acciones registradas, mas reciente primero, acotadas por cualquiera de
     * los filtros. Todos son opcionales; {@code identificadorAcceso} coincide
     * por fragmento, sin distinguir mayusculas.
     */
    @GetMapping
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public PaginaAuditoria buscar(
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @RequestParam(required = false) String identificadorAcceso,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) String tipoRecurso,
            @RequestParam(required = false) Long idRecurso,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return servicio.buscar(desde, hasta, identificadorAcceso, accion, tipoRecurso, idRecurso, pagina, tamano);
    }

    /** Acciones y tipos de recurso que existen en el registro, para los filtros. */
    @GetMapping("/catalogo")
    @PreAuthorize(Permisos.ADMINISTRADOR)
    public CatalogoAuditoria catalogo() {
        return servicio.catalogo();
    }
}
