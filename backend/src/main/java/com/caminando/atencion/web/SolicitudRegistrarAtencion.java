package com.caminando.atencion.web;

import com.caminando.inventario.web.InsumoSolicitud;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Registro o correccion de la atencion de una cita (RF-10; CU-10; ADR-097).
 * Todo es opcional: una atencion puede registrarse solo para cerrar la cita y
 * completarse despues. Los procedimientos deben ser activos y de la
 * especialidad del especialista de la cita (RB-27); eso lo valida el servicio.
 *
 * <p>{@code vincularAlPlan} (Fase 2, RF-25) pide que la atencion sea la
 * siguiente sesion del plan de tratamiento activo del paciente, con su {@code
 * evolucion}; el servicio comprueba que el especialista de la cita sea de
 * Fisioterapia y que haya plan activo. Una atencion ya vinculada no se
 * desvincula al corregirla: solo se edita la evolucion.
 *
 * <p>{@code insumos} (RB-28) es lo que la atencion consumio de verdad: el
 * formulario los propone desde los procedimientos y el especialista ajusta.
 * Reemplaza la lista entera; el inventario mueve solo la diferencia.
 */
public record SolicitudRegistrarAtencion(
        @Size(max = 4000, message = "supera los {max} caracteres") String observacion,
        @Size(max = 4000, message = "supera los {max} caracteres") String diagnostico,
        @Size(max = 4000, message = "supera los {max} caracteres") String indicaciones,
        @Min(value = 0, message = "va de 0 a 10") @Max(value = 10, message = "va de 0 a 10") Integer dolorInicio,
        @Positive(message = "debe ser mayor que cero") Integer proximaCitaDias,
        List<Long> idsProcedimientos,
        Boolean vincularAlPlan,
        @Size(max = 4000, message = "supera los {max} caracteres") String evolucion,
        @Valid List<InsumoSolicitud> insumos) {

    public SolicitudRegistrarAtencion {
        observacion = normalizar(observacion);
        diagnostico = normalizar(diagnostico);
        indicaciones = normalizar(indicaciones);
        idsProcedimientos = idsProcedimientos == null ? List.of() : List.copyOf(idsProcedimientos);
        // Envoltorio y no primitivo para que un cuerpo sin el campo (todas
        // las atenciones anteriores a Fase 2) siga siendo valido.
        vincularAlPlan = Boolean.TRUE.equals(vincularAlPlan);
        evolucion = normalizar(evolucion);
        insumos = insumos == null ? List.of() : List.copyOf(insumos);
    }

    /** Solo observacion, como la solicitud de Fase 1. */
    public static SolicitudRegistrarAtencion soloObservacion(String observacion) {
        return new SolicitudRegistrarAtencion(observacion, null, null, null, null, null, false, null, null);
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }
}
