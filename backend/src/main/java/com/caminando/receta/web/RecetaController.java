package com.caminando.receta.web;

import com.caminando.receta.service.ServicioReceta;
import com.caminando.security.Permisos;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de recetas (RF-16; CU-14). Cuelgan de la atencion de la cita porque es
 * desde ella que se emiten. La puerta por rol es la misma que la de la
 * atencion (Especialista, Recepcion, Administracion; ADR-094, ADR-117) y el
 * servicio deja pasar solo al especialista de la cita cuando quien emite
 * tiene perfil. No hay {@code PUT} ni {@code DELETE}: una receta es
 * inmutable (RB-33). El PDF se descarga por la ruta de documentos de la
 * historia.
 */
@RestController
@RequestMapping(RecetaController.RUTA_BASE)
@PreAuthorize(Permisos.ESPECIALISTA_RECEPCION_O_ADMINISTRADOR)
public class RecetaController {

    public static final String RUTA_BASE = "/api/citas/{idCita}/atencion/recetas";

    private final ServicioReceta recetas;

    public RecetaController(ServicioReceta recetas) {
        this.recetas = recetas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecetaDetalle emitir(@PathVariable Long idCita, @Valid @RequestBody SolicitudEmitirReceta solicitud) {
        return recetas.emitir(idCita, solicitud);
    }

    @GetMapping
    public List<RecetaDetalle> listar(@PathVariable Long idCita) {
        return recetas.listarPorCita(idCita);
    }
}
