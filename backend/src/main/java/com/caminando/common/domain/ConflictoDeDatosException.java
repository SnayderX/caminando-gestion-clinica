package com.caminando.common.domain;

/**
 * La operacion choca con un dato ya existente y no puede completarse. Cada
 * subclase aporta el codigo estable que el frontend usa para distinguir el
 * caso.
 */
public abstract class ConflictoDeDatosException extends RuntimeException {

    private final String codigo;

    protected ConflictoDeDatosException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
