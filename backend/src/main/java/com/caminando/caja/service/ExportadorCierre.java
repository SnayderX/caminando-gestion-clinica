package com.caminando.caja.service;

import com.caminando.common.exportacion.EscritorCsv;
import com.caminando.caja.web.CierreCajaDetalle;
import com.caminando.caja.web.TotalPorMetodo;
import com.caminando.caja.web.TotalPorTipo;
import com.caminando.pago.web.PagoDetalle;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * Escribe un cierre de caja como CSV (ADR-115): cabecera con la sede y el
 * arqueo, un bloque por metodo, otro por tipo y la lista de pagos del dia con
 * su estado. Lo que Excel necesita para cuadrar la caja sin abrir la
 * aplicacion.
 */
@Component
public class ExportadorCierre {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] csv(CierreCajaDetalle cierre, String clinica, ZoneId zona) {
        EscritorCsv csv = new EscritorCsv();
        csv.fila("Cierre de caja", clinica)
                .fila("Sede", cierre.sede().nombre())
                .fila("Fecha", cierre.fecha())
                .fila("Cerrado por", cierre.cerradoPor())
                .fila("Cerrado el", FECHA_HORA.format(cierre.cerradoEn().atZone(zona)))
                .fila("Total cobrado", cierre.totalCobrado())
                .fila("Efectivo esperado", cierre.efectivoEsperado())
                .fila("Efectivo contado", cierre.efectivoContado())
                .fila("Diferencia", cierre.diferencia())
                .fila("Descuentos", cierre.totales().descuentos())
                .fila("Pagos anulados", cierre.totales().cantidadAnulados(), cierre.totales().montoAnulado())
                .fila("Observaciones", cierre.observaciones())
                .vacia()
                .fila("Método", "Pagos", "Monto");
        for (TotalPorMetodo metodo : cierre.totales().porMetodo()) {
            csv.fila(metodo.etiqueta(), metodo.cantidad(), metodo.monto());
        }
        csv.vacia().fila("Concepto", "Pagos", "Importe original", "Descuento", "Monto");
        for (TotalPorTipo tipo : cierre.totales().porTipo()) {
            csv.fila(tipo.etiqueta(), tipo.cantidad(), tipo.importeOriginal(), tipo.descuento(), tipo.monto());
        }
        csv.vacia().fila(
                "Hora", "Concepto", "Tipo", "Método", "Importe original", "Descuento", "Monto", "Estado", "Registrado por",
                "Motivo del descuento", "Motivo de anulación");
        for (PagoDetalle pago : cierre.totales().pagos()) {
            csv.fila(
                    HORA.format(pago.registradoEn().atZone(zona)),
                    pago.concepto(),
                    pago.tipo().etiqueta(),
                    pago.descripcionMetodo(),
                    pago.importeOriginal(),
                    pago.descuento(),
                    pago.monto(),
                    pago.estado().etiqueta(),
                    pago.registradoPor(),
                    pago.motivoDescuento(),
                    pago.motivoAnulacion());
        }
        return csv.bytes();
    }
}
