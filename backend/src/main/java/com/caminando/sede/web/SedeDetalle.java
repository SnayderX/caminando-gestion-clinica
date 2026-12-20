package com.caminando.sede.web;

import com.caminando.sede.domain.Sede;
import java.util.List;

/**
 * Sede tal como la consulta, crea o edita el Administrador (RF-02, CU-03;
 * ADR-111). Ademas de lo que identifica a la sede, lleva los datos de contacto
 * que salen en los membretes, el estado y las otras sedes con las que comparte
 * pacientes (ADR-127); vacia si no comparte con ninguna.
 */
public record SedeDetalle(
        Long id,
        String codigo,
        String nombre,
        String direccion,
        String telefono,
        boolean activa,
        List<SedeResumen> compartePacientesCon) {

    /** {@code delGrupo}: las sedes de su grupo de pacientes, ella incluida o no. */
    public static SedeDetalle desde(Sede sede, List<Sede> delGrupo) {
        return new SedeDetalle(
                sede.getId(),
                sede.getCodigo(),
                sede.getNombre(),
                sede.getDireccion(),
                sede.getTelefono(),
                sede.isActiva(),
                delGrupo.stream()
                        .filter(otra -> !otra.getId().equals(sede.getId()))
                        .map(SedeResumen::desde)
                        .toList());
    }
}
