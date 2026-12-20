package com.caminando.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * Convierte un JWT ya verificado en la autenticacion de la peticion.
 *
 * <p>El usuario se relee desde la base de datos usando el claim {@code uid}: el
 * token acredita la identidad, pero los roles, permisos y sedes vigentes se
 * toman siempre del backend. Un usuario inexistente o inactivo invalida el
 * token aunque la firma sea correcta.
 */
@Component
public class ConversorJwtAUsuario implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UsuarioAutenticadoService usuarios;

    public ConversorJwtAUsuario(UsuarioAutenticadoService usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long idUsuario = idUsuarioDe(jwt);
        UsuarioAutenticado usuario;
        try {
            usuario = usuarios.porId(idUsuario);
        } catch (UsernameNotFoundException e) {
            throw new InvalidBearerTokenException("El usuario del token ya no existe.", e);
        }
        if (!usuario.isEnabled()) {
            throw new InvalidBearerTokenException("El usuario del token esta inactivo.");
        }
        return UsernamePasswordAuthenticationToken.authenticated(usuario, jwt, usuario.getAuthorities());
    }

    private Long idUsuarioDe(Jwt jwt) {
        Object valor = jwt.getClaim(ServicioTokens.CLAIM_ID_USUARIO);
        if (valor instanceof Number numero) {
            return numero.longValue();
        }
        throw new InvalidBearerTokenException("El token no identifica a un usuario.");
    }
}
