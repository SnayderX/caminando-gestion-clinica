package com.caminando.atencion.mapper;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.domain.ProcedimientoRealizado;
import com.caminando.atencion.web.AtencionDetalle;
import com.caminando.atencion.web.AtencionResumen;
import com.caminando.atencion.web.ProcedimientoRealizadoDetalle;
import com.caminando.atencion.web.SesionDePaquete;
import com.caminando.documento.domain.DocumentoClinico;
import com.caminando.documento.mapper.DocumentoClinicoMapper;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.fisioterapia.web.SesionResumen;
import com.caminando.inventario.mapper.InventarioMapper;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Atencion y los objetos de la API. */
@Component
public class AtencionMapper {

    private final DocumentoClinicoMapper documentos;
    private final InventarioMapper inventario;

    public AtencionMapper(DocumentoClinicoMapper documentos, InventarioMapper inventario) {
        this.documentos = documentos;
        this.inventario = inventario;
    }

    /**
     * @param fotos documentos clinicos vinculados a la atencion, mas reciente primero
     * @param editable si el usuario autenticado puede corregirla (RB-32)
     */
    public AtencionDetalle aDetalle(Atencion atencion, List<DocumentoClinico> fotos, boolean editable) {
        return aDetalle(atencion, fotos, editable, Map.of());
    }

    /**
     * @param numerosDeSesion numero de sesion consumida por id de procedimiento, dentro de su paquete
     *     (ADR-125); los que falten salen sin numero
     */
    public AtencionDetalle aDetalle(
            Atencion atencion, List<DocumentoClinico> fotos, boolean editable, Map<Long, Integer> numerosDeSesion) {
        return new AtencionDetalle(
                atencion.getId(),
                atencion.getCita().getId(),
                atencion.getObservacion(),
                atencion.getDiagnostico(),
                atencion.getIndicaciones(),
                atencion.getDolorInicio(),
                atencion.getProximaCitaDias(),
                procedimientosOrdenados(atencion)
                        .map(realizado -> new ProcedimientoRealizadoDetalle(
                                realizado.getProcedimiento().getId(),
                                realizado.getProcedimiento().getNombre(),
                                realizado.getPrecio(),
                                realizado.getPaquete() == null
                                        ? null
                                        : new SesionDePaquete(
                                                realizado.getPaquete().getId(),
                                                realizado.getPaquete().getNombre(),
                                                numerosDeSesion.get(realizado.getProcedimiento().getId()),
                                                realizado.getPaquete()
                                                        .sesionesDe(realizado.getProcedimiento().getId()))))
                        .toList(),
                fotos.stream().map(documentos::aResumen).toList(),
                sesionDe(atencion),
                inventario.aInsumosConsumidos(atencion.getInsumos()),
                atencion.importeTotal(),
                atencion.getCreatedAt(),
                atencion.getRegistradaPor() == null ? null : atencion.getRegistradaPor().getNombreParaMostrar(),
                atencion.getModificadaEn(),
                atencion.getModificadaPor() == null ? null : atencion.getModificadaPor().getNombreParaMostrar(),
                editable);
    }

    /** Para la lista de atenciones de la historia clinica (RB-18). */
    public AtencionResumen aResumen(Atencion atencion) {
        return new AtencionResumen(
                atencion.getId(),
                atencion.getCita().getId(),
                atencion.getCita().getFechaHoraInicio(),
                EspecialistaResumen.desde(atencion.getCita().getEspecialista()),
                atencion.getCita().getMotivo(),
                procedimientosOrdenados(atencion).map(realizado -> realizado.getProcedimiento().getNombre()).toList(),
                atencion.getDiagnostico(),
                atencion.getObservacion(),
                atencion.getDolorInicio(),
                atencion.getProximaCitaDias(),
                sesionDe(atencion),
                atencion.importeTotal(),
                atencion.getCreatedAt());
    }

    private static SesionResumen sesionDe(Atencion atencion) {
        return atencion.getSesion() == null ? null : SesionResumen.desde(atencion.getSesion());
    }

    /** Orden alfabetico para que la respuesta no dependa del orden de insercion. */
    private static Stream<ProcedimientoRealizado> procedimientosOrdenados(Atencion atencion) {
        return atencion.getProcedimientos().stream()
                .sorted(Comparator.comparing(realizado -> realizado.getProcedimiento().getNombre()));
    }
}
