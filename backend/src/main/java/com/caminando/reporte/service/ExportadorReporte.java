package com.caminando.reporte.service;

import com.caminando.common.exportacion.EscritorCsv;
import com.caminando.common.exportacion.PlantillaPdf;
import com.caminando.config.ClinicaProperties;
import com.caminando.reporte.web.ColumnaReporte;
import com.caminando.reporte.web.IndicadorReporte;
import com.caminando.reporte.web.ReporteDetalle;
import com.caminando.reporte.web.SeccionReporte;
import com.caminando.reporte.web.TipoValor;
import com.caminando.sede.web.SedeResumen;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Escribe un {@link ReporteDetalle} como CSV para Excel, y delega el PDF con
 * membrete en {@link PlantillaPdf} (RF-19, RF-20; ADR-116). Es el unico
 * componente de Reportes que conoce el formato de salida; el servicio solo
 * le entrega el DTO ya calculado.
 */
@Component
public class ExportadorReporte {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ClinicaProperties clinica;
    private final PlantillaPdf plantilla;

    public ExportadorReporte(ClinicaProperties clinica, PlantillaPdf plantilla) {
        this.clinica = clinica;
        this.plantilla = plantilla;
    }

    public byte[] csv(ReporteDetalle datos) {
        ZoneId zona = clinica.zona();
        EscritorCsv csv = new EscritorCsv();
        csv.fila(datos.titulo(), clinica.nombre())
                .fila("Sedes", datos.filtros().sedes().stream().map(SedeResumen::nombre).collect(Collectors.joining(", ")))
                .fila("Rango", datos.filtros().desde() + " a " + datos.filtros().hasta());
        if (datos.filtros().especialista() != null) {
            csv.fila("Especialista", datos.filtros().especialista());
        }
        csv.vacia().fila("Indicador", "Valor", "Detalle");
        for (IndicadorReporte indicador : datos.indicadores()) {
            csv.fila(indicador.etiqueta(), valorCsv(indicador.valor(), indicador.tipo(), zona), indicador.detalle());
        }

        for (SeccionReporte seccion : datos.secciones()) {
            csv.vacia().fila(seccion.titulo());
            csv.fila(seccion.columnas().stream().map(ColumnaReporte::etiqueta).toArray());
            if (seccion.filas().isEmpty()) {
                csv.fila((Object) seccion.textoVacio());
            } else {
                for (Map<String, Object> fila : seccion.filas()) {
                    csv.fila(seccion.columnas().stream()
                            .map(columna -> valorCsv(fila.get(columna.clave()), columna.tipo(), zona))
                            .toArray());
                }
                if (seccion.totales() != null && !seccion.totales().isEmpty()) {
                    List<ColumnaReporte> columnas = seccion.columnas();
                    Object[] celdas = new Object[columnas.size()];
                    celdas[0] = "Total";
                    for (int i = 1; i < columnas.size(); i++) {
                        celdas[i] = valorCsv(seccion.totales().get(columnas.get(i).clave()), columnas.get(i).tipo(), zona);
                    }
                    csv.fila(celdas);
                }
            }
        }

        csv.vacia()
                .fila("Generado por", datos.generadoPor())
                .fila("Generado el", FECHA_HORA.format(datos.generadoEn().atZone(zona)));
        return csv.bytes();
    }

    public byte[] pdf(ReporteDetalle datos, String direccionSede, String telefonoSede) {
        return plantilla.generar(datos, clinica.nombre(), direccionSede, telefonoSede, clinica.zona());
    }

    /** El CSV deja que {@link EscritorCsv} formatee numeros y montos; solo las fechas necesitan zona horaria aqui. */
    private static Object valorCsv(Object valor, TipoValor tipo, ZoneId zona) {
        if (valor == null || tipo != TipoValor.FECHA) {
            return valor;
        }
        if (valor instanceof Instant instante) {
            return FECHA_HORA.format(instante.atZone(zona));
        }
        if (valor instanceof LocalDate fecha) {
            return fecha.toString();
        }
        return valor.toString();
    }
}
