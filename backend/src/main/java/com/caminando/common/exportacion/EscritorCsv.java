package com.caminando.common.exportacion;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * CSV pensado para Excel en español: UTF-8 con BOM (para que reconozca las
 * tildes), punto y coma como separador (la coma es el decimal en es-PE) y
 * decimales con punto. Cada celda con separador, comillas o salto de linea
 * va entre comillas.
 */
public final class EscritorCsv {

    private static final char SEPARADOR = ';';
    private static final String BOM = "﻿";

    private final StringBuilder texto = new StringBuilder(BOM);

    public EscritorCsv fila(Object... celdas) {
        texto.append(String.join(String.valueOf(SEPARADOR), Arrays.stream(celdas).map(EscritorCsv::celda).toList()))
                .append("\r\n");
        return this;
    }

    /** Fila vacia, para separar bloques. */
    public EscritorCsv vacia() {
        texto.append("\r\n");
        return this;
    }

    public byte[] bytes() {
        return texto.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String celda(Object valor) {
        if (valor == null) {
            return "";
        }
        String cadena = valor instanceof BigDecimal decimal ? decimal.toPlainString() : valor.toString();
        if (cadena.indexOf(SEPARADOR) >= 0 || cadena.indexOf('"') >= 0 || cadena.indexOf('\n') >= 0
                || cadena.indexOf('\r') >= 0) {
            return '"' + cadena.replace("\"", "\"\"") + '"';
        }
        return cadena;
    }
}
