package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * El nombre del rol persistido debe producir siempre la misma authority, sin
 * depender de acentos ni de mayusculas.
 */
class AutoridadesTest {

    @Test
    void normalizaElNombreDelRolAUnaAuthorityEstable() {
        assertThat(Autoridades.deRol("Recepción")).isEqualTo("ROLE_RECEPCION");
        assertThat(Autoridades.deRol("Administrador")).isEqualTo("ROLE_ADMINISTRADOR");
        assertThat(Autoridades.deRol("cierre de caja")).isEqualTo("ROLE_CIERRE_DE_CAJA");
    }

    @Test
    void coincideConLaAuthorityDeclaradaPorLosRolesAprobados() {
        for (RolSistema rol : RolSistema.values()) {
            assertThat(Autoridades.deRol(rol.nombre())).isEqualTo(rol.autoridad());
        }
    }

    @Test
    void conservaLiteralElCodigoDePermiso() {
        assertThat(Autoridades.dePermiso("paciente:registrar")).isEqualTo("PERM_paciente:registrar");
    }
}
