package com.caminando.common.domain;

/**
 * El recurso solicitado no existe. Cada subclase aporta el codigo estable que
 * el frontend usa para distinguir el caso.
 */
public abstract class RecursoNoEncontradoException extends RuntimeException {

    private final String codigo;

    protected RecursoNoEncontradoException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
