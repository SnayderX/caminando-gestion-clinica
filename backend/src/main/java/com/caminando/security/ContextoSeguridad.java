package com.caminando.security;

import java.util.Optional;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Punto unico de acceso al usuario autenticado y a su alcance por sede.
 *
 * <p>Los servicios de negocio deben apoyarse en este componente en lugar de
 * leer el {@code SecurityContextHolder} directamente, de forma que la
 * validacion de sede quede centralizada en el backend (ADR-026, RNF-02).
 */
@Component
public class ContextoSeguridad {

    public Optional<UsuarioAutenticado> usuarioActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            return Optional.empty();
        }
        if (autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario) {
            return Optional.of(usuario);
        }
        return Optional.empty();
    }

    public UsuarioAutenticado exigirUsuarioActual() {
        return usuarioActual().orElseThrow(
                () -> new AuthenticationCredentialsNotFoundException("No hay un usuario autenticado."));
    }

    /**
     * Indica si el usuario autenticado puede operar sobre la sede indicada: la
     * tiene asignada (RB-04) o es Administrador (ADR-055).
     */
    public boolean puedeOperarEnSede(Long idSede) {
        return usuarioActual().map(usuario -> usuario.puedeOperarEnSede(idSede)).orElse(false);
    }

    /**
     * Comprueba el alcance por sede antes de ejecutar una operacion.
     *
     * @throws AccesoSedeDenegadoException si la sede no esta asignada al usuario
     */
    public void exigirAccesoASede(Long idSede) {
        if (!puedeOperarEnSede(idSede)) {
            throw new AccesoSedeDenegadoException(idSede);
        }
    }
}
