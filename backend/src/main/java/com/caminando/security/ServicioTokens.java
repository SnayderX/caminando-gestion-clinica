package com.caminando.security;

import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Emision del JWT de acceso (ADR-026).
 *
 * <p>El token identifica al usuario mediante el claim {@code uid}. Los claims
 * de roles y sedes son informativos para el frontend: la autorizacion efectiva
 * se resuelve siempre releyendo el usuario en el backend.
 */
@Service
public class ServicioTokens {

    /** Identificador del usuario dentro del token. */
    public static final String CLAIM_ID_USUARIO = "uid";
    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_SEDES = "sedes";

    private final JwtEncoder codificador;
    private final JwtProperties propiedades;

    public ServicioTokens(JwtEncoder codificador, JwtProperties propiedades) {
        this.codificador = codificador;
        this.propiedades = propiedades;
    }

    public TokenEmitido emitir(UsuarioAutenticado usuario) {
        Instant emitidoEn = Instant.now();
        Instant expiraEn = emitidoEn.plus(propiedades.duracion());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(propiedades.emisor())
                .issuedAt(emitidoEn)
                .expiresAt(expiraEn)
                .subject(usuario.getUsername())
                .claim(CLAIM_ID_USUARIO, usuario.id())
                .claim(CLAIM_ROLES, usuario.roles())
                .claim(CLAIM_SEDES, usuario.sedes().stream().map(SedeAutorizada::id).toList())
                .build();

        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = codificador.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenEmitido(token, expiraEn, propiedades.duracion().toSeconds());
    }

    /**
     * @param token valor del JWT firmado
     * @param expiraEn instante en el que el token deja de ser valido
     * @param duracionSegundos validez total del token
     */
    public record TokenEmitido(String token, Instant expiraEn, long duracionSegundos) {    }
}
