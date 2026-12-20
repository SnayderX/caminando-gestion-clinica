package com.caminando.security;

/**
 * Expresiones de {@code @PreAuthorize} de la matriz fija de permisos por rol
 * (RF-21, ADR-117): Administrador tiene todo; Especialista no cambia
 * (ADR-091); Recepcion gestiona pacientes, agenda, atencion, historia clinica,
 * documentos, ventas y pagos; Caja solo consulta pacientes, agenda, ventas y
 * pagos, ademas de operar caja y ver reportes.
 *
 * <p>Jefe de area (ADR-123): donde una expresion nombra al Administrador, el
 * Jefe de area tambien entra, salvo en {@link #ADMINISTRADOR}, que queda para
 * lo que es de todas las sedes (catalogos, sedes, parametros, auditoria). Su
 * limite a una sede lo pone el alcance por sede de cada servicio (RB-04).
 *
 * <p>Cada controlador importa estas constantes en vez de declarar su propia
 * copia del literal, para que la matriz viva en un solo sitio.
 */
public final class Permisos {

    /** Solo el Administrador general: lo que es de todas las sedes. */
    public static final String ADMINISTRADOR = "hasAuthority('ROLE_ADMINISTRADOR')";

    /** Administrador o Jefe de area, este en su sede: usuarios, especialistas, inventario. */
    public static final String ADMINISTRACION = "hasAnyAuthority('ROLE_ADMINISTRADOR','ROLE_JEFE_AREA')";

    public static final String ESPECIALISTA = "hasAuthority('ROLE_ESPECIALISTA')";

    public static final String RECEPCION_O_ADMINISTRADOR =
            "hasAnyAuthority('ROLE_RECEPCION','ROLE_ADMINISTRADOR','ROLE_JEFE_AREA')";

    public static final String ESPECIALISTA_RECEPCION_O_ADMINISTRADOR =
            "hasAnyAuthority('ROLE_ESPECIALISTA','ROLE_RECEPCION','ROLE_ADMINISTRADOR','ROLE_JEFE_AREA')";

    public static final String CAJA_O_ADMINISTRADOR =
            "hasAnyAuthority('ROLE_CAJA','ROLE_ADMINISTRADOR','ROLE_JEFE_AREA')";

    /**
     * Quien ve cobranza: paquetes, cuotas y recordatorios del paciente
     * (ADR-125). Todos menos el Especialista, que no ve pagos (ADR-091).
     */
    public static final String RECEPCION_CAJA_O_ADMINISTRADOR =
            "hasAnyAuthority('ROLE_RECEPCION','ROLE_CAJA','ROLE_ADMINISTRADOR','ROLE_JEFE_AREA')";

    /**
     * Lecturas comunes de pacientes y agenda: todos los roles del sistema
     * (RolSistema) pueden consultarlas, aunque solo Recepcion y Administracion
     * (o Especialista donde ya corresponde) pueden escribir. Caja consulta sin
     * gestionar (RF-21).
     */
    public static final String CUALQUIER_ROL_DE_ATENCION =
            "hasAnyAuthority('ROLE_CAJA','ROLE_RECEPCION','ROLE_ESPECIALISTA','ROLE_ADMINISTRADOR','ROLE_JEFE_AREA')";

    private Permisos() {}
}
