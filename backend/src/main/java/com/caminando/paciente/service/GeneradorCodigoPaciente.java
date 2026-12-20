package com.caminando.paciente.service;

import com.caminando.sede.domain.Sede;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Genera el codigo de paciente a partir de la sede de registro (ADR-065).
 *
 * <p>Formato {@code {CODIGO_SEDE}-{CORRELATIVO}} con el correlativo a seis
 * digitos y ceros a la izquierda: AM-000001, AM-000002, KI-000001. El prefijo
 * sale de {@code sede.codigo}, de modo que una sede nueva no obliga a tocar
 * este codigo.
 *
 * <p>El correlativo es independiente por sede y vive en la propia sede. Este
 * componente lo incrementa sobre una entidad ya bloqueada por
 * {@code SedeRepository.bloquearParaCorrelativo}: fuera de esa transaccion no
 * ofrece ninguna garantia frente a altas simultaneas.
 */
@Component
public class GeneradorCodigoPaciente {

    private static final String SEPARADOR = "-";
    private static final String FORMATO_CORRELATIVO = "%06d";

    /**
     * Reserva el siguiente correlativo de la sede y devuelve el codigo.
     *
     * @param sede sede de registro, cargada con bloqueo dentro de la
     *     transaccion de alta
     */
    public String siguienteCodigo(Sede sede) {
        long correlativo = sede.getCorrelativoPaciente() + 1;
        sede.setCorrelativoPaciente(correlativo);
        return sede.getCodigo()
                + SEPARADOR
                + String.format(Locale.ROOT, FORMATO_CORRELATIVO, correlativo);
    }
}
