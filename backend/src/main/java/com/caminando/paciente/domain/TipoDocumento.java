package com.caminando.paciente.domain;

/**
 * Documento de identidad del paciente (decision del 2026-12-10). El numero se
 * guarda en {@code dni}, que conserva su nombre para no romper la API: con
 * {@link #CARNET_EXTRANJERIA} guarda el numero del carnet.
 *
 * <p>La unicidad es por tipo y numero dentro del grupo de pacientes: un carnet
 * solo choca con otro carnet igual, nunca con un DNI.
 */
public enum TipoDocumento {
    /** DNI peruano: exactamente ocho digitos (ADR-072). */
    DNI("DNI"),
    /** Carnet de extranjeria: de 9 a 12 letras o digitos. */
    CARNET_EXTRANJERIA("carnet de extranjería");

    private final String etiqueta;

    TipoDocumento(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** ¿El numero tiene el formato de este tipo? */
    public boolean admite(String numero) {
        return switch (this) {
            case DNI -> numero.matches("\\d{8}");
            case CARNET_EXTRANJERIA -> numero.matches("[A-Z0-9]{9,12}");
        };
    }
}
