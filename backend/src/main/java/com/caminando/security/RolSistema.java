package com.caminando.security;

/**
 * Roles iniciales aprobados en ADR-049, con los nombres tal como se persisten
 * (ADR-056). La enumeracion no sustituye a la entidad {@code Rol}: solo da
 * nombres estables para las expresiones de autorizacion y para el bootstrap del
 * primer Administrador. Lo que puede hacer cada rol es la matriz fija de
 * {@link com.caminando.security.Permisos} (RF-21, ADR-117).
 */
public enum RolSistema {
    ADMINISTRADOR,
    RECEPCION,
    ESPECIALISTA,
    CAJA,
    /**
     * Administrador de una sola sede (reunion con el cliente del 2026-10-08,
     * ADR-123): opera como el Administrador pero dentro del alcance por sede
     * de {@code usuario_sede}, y lo que es de todas las sedes solo lo consulta.
     */
    JEFE_AREA;

    /** Nombre del rol tal como se almacena en la tabla {@code rol}. */
    public String nombre() {
        return name();
    }

    /** Authority asociada, con el prefijo que usa Spring Security. */
    public String autoridad() {
        return Autoridades.PREFIJO_ROL + name();
    }
}
