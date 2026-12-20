package com.caminando.paciente.web;

import com.caminando.paciente.domain.TipoDocumento;

import com.caminando.sede.web.SedeResumen;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Paciente tal como aparece en el listado y en los resultados de busqueda.
 *
 * <p>Incluye el celular porque el listado es desde donde recepcion llama al
 * paciente: sin el habria que abrir la ficha de uno en uno. Incluye la fecha
 * de nacimiento (opcional) porque la tarjeta de la cita en la agenda muestra
 * la edad (reunion con el cliente del 2026-09-04); la edad se calcula en
 * pantalla, que es donde se sabe que dia es hoy para quien mira.
 *
 * <p>{@code ultimaCita} es la fecha de la cita mas reciente del paciente, de
 * cualquier estado, derivada de {@code Cita} en cada consulta (RB-18,
 * ADR-033); nula si nunca tuvo ninguna. Solo se calcula en el listado
 * paginado de pacientes -- en el resto de respuestas que reutilizan este DTO
 * (una cita, la historia clinica) llega nula porque esa pantalla no la
 * necesita.
 *
 * <p>{@code nuevo} (decision del 2026-12-08) dice si el paciente nunca tuvo una
 * atencion: ni una cita {@code ATENDIDO} ni una visita atendida del sistema
 * anterior (ADR-129). Como {@code ultimaCita}, solo se calcula en el listado y
 * la busqueda, que es desde donde Nueva cita elige al paciente; en el resto
 * llega nulo.
 */
public record PacienteResumen(
        Long id,
        String codigo,
        /** Etiqueta del folder fisico (reunion del 2026-09-04); nula sin apellidos. La tarjeta de la cita la muestra. */
        String codigoArchivo,
        /** Del sistema anterior (decision del 2026-12-12): el de las carpetas de antes; nulo en los de Caminando. */
        String codigoArchivoAnterior,
        /** Marca que todos ven, con su motivo (reunion del 2026-09-04): la tarjeta de la cita y la nueva cita la avisan. */
        boolean problematico,
        String motivoProblematico,
        String nombres,
        String apellidos,
        String dni,
        /** DNI o carnet de extranjeria (decision del 2026-12-10). */
        TipoDocumento tipoDocumento,
        String celular,
        LocalDate fechaNacimiento,
        SedeResumen sedeRegistro,
        Instant ultimaCita,
        Boolean nuevo) {}
