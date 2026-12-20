package com.caminando.receta.service;

import com.caminando.receta.domain.LineaReceta;
import java.time.LocalDate;
import java.util.List;

/**
 * Todo lo que el PDF de la receta imprime (RF-16): el membrete (clinica,
 * sede, especialista con sus especialidades), el paciente (nombre, codigo,
 * DNI, edad), el diagnostico de la atencion, la fecha, las lineas, las
 * indicaciones generales y las recomendaciones. Diagnostico, edad y
 * recomendaciones los pidio el cliente el 2026-09-04. Es un valor puro para
 * que el generador no dependa de las entidades.
 *
 * @param direccionSede direccion de la sede para el membrete; nula si no se registro (ADR-111)
 * @param telefonoSede telefono de la sede para el membrete; nulo si no se registro (ADR-111)
 * @param especialidades nombres de las especialidades del especialista; puede estar vacia
 * @param dni puede ser nulo si el paciente no lo registro
 * @param edad en anos cumplidos a la fecha de emision; nula si el paciente no tiene fecha de nacimiento
 * @param diagnostico el de la atencion; puede ser nulo
 * @param recomendaciones cuidados generales; puede ser nulo
 */
public record DatosReceta(
        String clinica,
        String sede,
        String direccionSede,
        String telefonoSede,
        String especialista,
        List<String> especialidades,
        String paciente,
        String codigoPaciente,
        String dni,
        Integer edad,
        String diagnostico,
        LocalDate fecha,
        List<LineaReceta> lineas,
        String indicaciones,
        String recomendaciones) {}
