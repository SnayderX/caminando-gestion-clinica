package com.caminando.receta.web;

import com.caminando.historiaclinica.web.RestriccionesHistoria;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Emision de una receta (RF-16, CU-14): al menos una linea con medicamento,
 * indicaciones generales opcionales (como tomar los medicamentos) y
 * recomendaciones opcionales (cuidados generales; pedido del cliente del
 * 2026-09-04). No hay edicion: una receta emitida es inmutable (RB-33) y se
 * corrige emitiendo otra.
 */
public record SolicitudEmitirReceta(
        @NotEmpty(message = "debe tener al menos un medicamento") @Valid List<LineaSolicitud> lineas,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String indicaciones,
        @Size(max = RestriccionesHistoria.MAX_TEXTO_LARGO, message = RestriccionesHistoria.MENSAJE_LARGO)
                String recomendaciones) {

    public SolicitudEmitirReceta {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
        indicaciones = RestriccionesHistoria.normalizar(indicaciones);
        recomendaciones = RestriccionesHistoria.normalizar(recomendaciones);
    }

    /** Una linea: solo el medicamento es obligatorio; el resto, texto libre. */
    public record LineaSolicitud(
            @NotBlank(message = "es obligatorio")
                    @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                    String medicamento,
            @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                    String dosis,
            @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                    String frecuencia,
            @Size(max = RestriccionesHistoria.MAX_TEXTO_CORTO, message = RestriccionesHistoria.MENSAJE_LARGO)
                    String duracion,
            /** Producto de venta (decision del 2026-12-10): su nombre reemplaza a {@code medicamento}. */
            Long idProducto,
            /** Unidades del producto; sin ella, una. */
            @Positive(message = "debe ser mayor que cero") Integer cantidad) {

        public LineaSolicitud {
            medicamento = RestriccionesHistoria.normalizar(medicamento);
            dosis = RestriccionesHistoria.normalizar(dosis);
            frecuencia = RestriccionesHistoria.normalizar(frecuencia);
            duracion = RestriccionesHistoria.normalizar(duracion);
            cantidad = idProducto == null ? null : (cantidad == null ? 1 : cantidad);
        }
    }
}
