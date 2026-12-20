package com.caminando.paquete.web;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

/**
 * Asignar un paquete del catalogo a un paciente (ADR-125): la sede donde se
 * vende, que cobrara las cuotas, y un vencimiento por cuota. La pantalla los
 * propone mensuales; aqui solo se exige uno por cuota.
 */
public record SolicitudAsignarPaquete(
        @NotNull(message = "es obligatorio") Long idPaquete,
        @NotNull(message = "es obligatoria") Long idSede,
        @NotEmpty(message = "son obligatorios") List<@NotNull(message = "es obligatorio") LocalDate> vencimientos) {}
