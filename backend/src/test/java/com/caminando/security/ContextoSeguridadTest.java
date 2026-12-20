package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Alcance por sede del usuario autenticado (RB-04, RNF-02). La comprobacion se
 * hace en el backend, sin depender de lo que envie el cliente.
 */
class ContextoSeguridadTest {

    private final ContextoSeguridad contexto = new ContextoSeguridad();

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    private static UsuarioAutenticado usuarioConSedes(SedeAutorizada... sedes) {
        return usuarioConRolYSedes(RolSistema.RECEPCION.nombre(), sedes);
    }

    private static UsuarioAutenticado usuarioConRolYSedes(String rol, SedeAutorizada... sedes) {
        return new UsuarioAutenticado(
                1L,
                "usuario",
                "Usuario de pruebas",
                "{bcrypt}hash",
                true,
                List.of(rol),
                List.of(),
                List.of(sedes));
    }

    private static void autenticar(UsuarioAutenticado usuario) {
        SecurityContextHolder.getContext()
                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        usuario, null, usuario.getAuthorities()));
    }

    @Test
    void permiteOperarSobreUnaSedeAsignada() {
        autenticar(usuarioConSedes(new SedeAutorizada(1L, "AM", "América", true)));

        assertThat(contexto.puedeOperarEnSede(1L)).isTrue();
        contexto.exigirAccesoASede(1L);
    }

    @Test
    void rechazaOperarSobreUnaSedeNoAsignada() {
        autenticar(usuarioConSedes(new SedeAutorizada(1L, "AM", "América", true)));

        assertThat(contexto.puedeOperarEnSede(2L)).isFalse();
        assertThatThrownBy(() -> contexto.exigirAccesoASede(2L))
                .isInstanceOf(AccesoSedeDenegadoException.class);
    }

    @Test
    void reconoceTodasLasSedesDeUnUsuarioMultisede() {
        UsuarioAutenticado usuario = usuarioConSedes(
                new SedeAutorizada(1L, "AM", "América", true), new SedeAutorizada(3L, "LA", "Larco", true));
        autenticar(usuario);

        assertThat(usuario.idsSedes()).containsExactlyInAnyOrder(1L, 3L);
        assertThat(contexto.puedeOperarEnSede(1L)).isTrue();
        assertThat(contexto.puedeOperarEnSede(3L)).isTrue();
        assertThat(contexto.puedeOperarEnSede(2L)).isFalse();
    }

    @Test
    void elAdministradorOperaSobreCualquierSedeSinEstarEnUsuarioSede() {
        UsuarioAutenticado administrador =
                usuarioConRolYSedes(RolSistema.ADMINISTRADOR.nombre());
        autenticar(administrador);

        assertThat(administrador.esAdministrador()).isTrue();
        assertThat(administrador.idsSedes()).isEmpty();
        assertThat(contexto.puedeOperarEnSede(1L)).isTrue();
        assertThat(contexto.puedeOperarEnSede(99L)).isTrue();
        assertThat(contexto.puedeOperarEnSede(null)).isFalse();
        contexto.exigirAccesoASede(99L);
    }

    @Test
    void losDemasRolesSiguenLimitadosASusSedes() {
        for (RolSistema rol : List.of(RolSistema.RECEPCION, RolSistema.ESPECIALISTA, RolSistema.CAJA)) {
            autenticar(usuarioConRolYSedes(rol.nombre(), new SedeAutorizada(1L, "AM", "América", true)));

            assertThat(contexto.puedeOperarEnSede(1L)).isTrue();
            assertThat(contexto.puedeOperarEnSede(2L)).isFalse();
            assertThatThrownBy(() -> contexto.exigirAccesoASede(2L))
                    .isInstanceOf(AccesoSedeDenegadoException.class);
        }
    }

    @Test
    void rechazaUnaSedeNulaYSinUsuarioAutenticado() {
        autenticar(usuarioConSedes(new SedeAutorizada(1L, "AM", "América", true)));
        assertThat(contexto.puedeOperarEnSede(null)).isFalse();

        SecurityContextHolder.clearContext();
        assertThat(contexto.usuarioActual()).isEmpty();
        assertThat(contexto.puedeOperarEnSede(1L)).isFalse();
        assertThatThrownBy(contexto::exigirUsuarioActual)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
