package com.caminando.procedimiento.mapper;

import com.caminando.especialista.web.EspecialidadResumen;
import com.caminando.inventario.mapper.InventarioMapper;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.web.ProcedimientoDetalle;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Procedimiento y los objetos de la API. */
@Component
public class ProcedimientoMapper {

    private final InventarioMapper inventario;

    public ProcedimientoMapper(InventarioMapper inventario) {
        this.inventario = inventario;
    }

    public ProcedimientoDetalle aDetalle(Procedimiento procedimiento) {
        return new ProcedimientoDetalle(
                procedimiento.getId(),
                procedimiento.getNombre(),
                procedimiento.getEspecialidades().stream().map(EspecialidadResumen::desde).toList(),
                procedimiento.getDuracionSugeridaMinutos(),
                procedimiento.getPrecioReferencia(),
                procedimiento.isActivo(),
                inventario.aInsumos(procedimiento.getInsumos()));
    }
}
