package com.caminando.paciente.web;

import com.caminando.paciente.domain.TipoDocumento;

import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.sede.web.SedeResumen;
import java.time.LocalDate;

/**
 * Paciente completo. La sede de registro se devuelve siempre porque la pantalla
 * la muestra como dato no editable (ADR-025, ADR-066).
 *
 * <p>Desde la reunion con el cliente del 2026-09-04: el codigo de archivo
 * fisico (nulo mientras no tenga apellidos), el especialista preferido
 * (opcional) y la marca de problematico con su motivo, que todos ven aunque
 * solo Administracion la cambie.
 *
 * <p>{@code nuevo} (decision del 2026-12-08): nunca tuvo una atencion, ni en
 * Caminando ni en el sistema anterior (ADR-129). Se calcula, no se guarda.
 */
public record PacienteDetalle(
        Long id,
        String codigo,
        String codigoArchivo,
        /** Del sistema anterior (decision del 2026-12-12): el de las carpetas de antes; nulo en los de Caminando. */
        String codigoArchivoAnterior,
        SedeResumen sedeRegistro,
        String nombres,
        String apellidos,
        String dni,
        /** DNI o carnet de extranjeria (decision del 2026-12-10). */
        TipoDocumento tipoDocumento,
        String domicilio,
        String telefono,
        String celular,
        String email,
        LocalDate fechaNacimiento,
        EspecialistaResumen especialistaPreferido,
        boolean problematico,
        String motivoProblematico,
        boolean nuevo) {}
