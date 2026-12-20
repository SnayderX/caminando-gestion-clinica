package com.caminando.common.exportacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * El CSV compartido por Caja y Reportes (ADR-115, ADR-116): BOM UTF-8 para
 * que Excel reconozca las tildes, punto y coma como separador, decimales de
 * {@link BigDecimal} con punto y celdas con comillas cuando el texto trae el
 * separador, comillas o saltos de linea.
 */
class EscritorCsvTest {

    @Test
    void empiezaConElBomUtf8() {
        byte[] bytes = new EscritorCsv().fila("a").bytes();
        assertThat(new String(bytes, StandardCharsets.UTF_8)).startsWith("﻿");
    }

    @Test
    void separaLasCeldasConPuntoYComaYTerminaLaFilaConCrLf() {
        String texto = texto(new EscritorCsv().fila("Sede", "Monto"));
        assertThat(texto).isEqualTo("Sede;Monto\r\n");
    }

    @Test
    void losDecimalesDeBigDecimalUsanPunto() {
        String texto = texto(new EscritorCsv().fila(new BigDecimal("1234.50")));
        assertThat(texto).isEqualTo("1234.50\r\n");
    }

    @Test
    void unaCeldaNulaQuedaVacia() {
        String texto = texto(new EscritorCsv().fila("Motivo", (Object) null));
        assertThat(texto).isEqualTo("Motivo;\r\n");
    }

    @Test
    void unaCeldaConSeparadorComillasOSaltoDeLineaVaEntreComillas() {
        String texto = texto(new EscritorCsv().fila("Contiene ; punto y coma", "Con \"comillas\"", "Con\nsalto"));
        assertThat(texto).isEqualTo("\"Contiene ; punto y coma\";\"Con \"\"comillas\"\"\";\"Con\nsalto\"\r\n");
    }

    @Test
    void unaFilaVaciaSeparaBloques() {
        String texto = texto(new EscritorCsv().fila("Uno").vacia().fila("Dos"));
        assertThat(texto).isEqualTo("Uno\r\n\r\nDos\r\n");
    }

    private static String texto(EscritorCsv csv) {
        // El BOM no es visible como caracter normal: se descarta para comparar el contenido.
        return new String(csv.bytes(), StandardCharsets.UTF_8).replace("﻿", "");
    }
}
