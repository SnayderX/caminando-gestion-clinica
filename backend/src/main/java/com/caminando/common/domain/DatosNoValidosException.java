package com.caminando.common.domain;

/**
 * La peticion es sintacticamente correcta pero sus datos no son admisibles.
 *
 * <p>Complementa a Bean Validation, que cubre los cuerpos JSON: aqui caben las
 * comprobaciones que no se pueden expresar como anotacion, como el formato o el
 * tamano de un archivo subido. Cada subclase aporta el codigo estable que el
 * frontend usa para distinguir el caso.
 */
public abstract class DatosNoValidosException extends RuntimeException {

    private final String codigo;

    protected DatosNoValidosException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
