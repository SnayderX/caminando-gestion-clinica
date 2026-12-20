package com.caminando.recordatorio.web;

import com.caminando.recordatorio.domain.RecordatorioPaciente;
import java.time.Instant;
import java.time.LocalDate;

/** Recordatorio del paciente, con quien lo creo y, si ya esta hecho, quien lo marco (ADR-125). */
public record RecordatorioDetalle(
        Long id,
        LocalDate fecha,
        String texto,
        String creadoPor,
        Instant creadoEn,
        String hechoPor,
        Instant hechoEn) {

    public static RecordatorioDetalle desde(RecordatorioPaciente recordatorio) {
        return new RecordatorioDetalle(
                recordatorio.getId(),
                recordatorio.getFecha(),
                recordatorio.getTexto(),
                recordatorio.getCreadoPor().getNombreParaMostrar(),
                recordatorio.getCreadoEn(),
                recordatorio.getHechoPor() == null ? null : recordatorio.getHechoPor().getNombreParaMostrar(),
                recordatorio.getHechoEn());
    }
}
