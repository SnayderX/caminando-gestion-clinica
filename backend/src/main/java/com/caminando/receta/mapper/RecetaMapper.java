package com.caminando.receta.mapper;

import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.receta.domain.Receta;
import com.caminando.receta.web.LineaRecetaDetalle;
import com.caminando.receta.web.RecetaDetalle;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Receta y los objetos de la API. */
@Component
public class RecetaMapper {

    public RecetaDetalle aDetalle(Receta receta) {
        return new RecetaDetalle(
                receta.getId(),
                receta.getAtencion().getCita().getId(),
                receta.getAtencion().getCita().getPaciente().getId(),
                receta.getDocumento().getId(),
                receta.getDocumento().getNombreArchivo(),
                EspecialistaResumen.desde(receta.getEspecialista()),
                receta.getLineas().stream()
                        .map(linea -> new LineaRecetaDetalle(
                                linea.getMedicamento(),
                                linea.getDosis(),
                                linea.getFrecuencia(),
                                linea.getDuracion(),
                                linea.getIdProducto(),
                                linea.getCantidad()))
                        .toList(),
                receta.getIndicaciones(),
                receta.getRecomendaciones(),
                receta.getEmitidaEn(),
                receta.getEmitidaPor().getNombreParaMostrar());
    }
}
