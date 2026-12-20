package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Emision y validacion del JWT: claims, caducidad y rechazo de tokens que no
 * proceden de este backend.
 */
class ServicioTokensTest {

    private static final String SECRETO = "secreto-solo-para-pruebas-automatizadas-32b";
    private static final String OTRO_SECRETO = "otro-secreto-distinto-para-pruebas-de-32b";

    private final JwtProperties propiedades =
            new JwtProperties(SECRETO, "caminando", Duration.ofHours(1));
    private final ServicioTokens servicio =
            new ServicioTokens(new NimbusJwtEncoder(new ImmutableSecret<>(clave(SECRETO))), propiedades);

    private static SecretKey clave(String secreto) {
        return new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    private static JwtDecoder decodificador(String secreto) {
        return NimbusJwtDecoder.withSecretKey(clave(secreto)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static UsuarioAutenticado usuario() {
        return new UsuarioAutenticado(
                7L,
                "recepcion.america",
                "Rocío Vargas",
                "{bcrypt}$2a$10$hashirrelevanteparaestaprueba",
                true,
                List.of("Recepción"),
                List.of(),
                List.of(new SedeAutorizada(1L, "AM", "América", true)));
    }

    @Test
    void emiteUnTokenQueIdentificaAlUsuarioYSusSedes() {
        ServicioTokens.TokenEmitido emitido = servicio.emitir(usuario());
        Jwt token = decodificador(SECRETO).decode(emitido.token());

        Object idUsuario = token.getClaim(ServicioTokens.CLAIM_ID_USUARIO);
        List<?> sedes = token.getClaim(ServicioTokens.CLAIM_SEDES);

        assertThat(token.getSubject()).isEqualTo("recepcion.america");
        assertThat(token.getClaimAsString("iss")).isEqualTo("caminando");
        assertThat(((Number) idUsuario).longValue()).isEqualTo(7L);
        assertThat(token.getClaimAsStringList(ServicioTokens.CLAIM_ROLES)).containsExactly("Recepción");
        assertThat(sedes).extracting(sede -> ((Number) sede).longValue()).containsExactly(1L);
    }

    @Test
    void fijaLaCaducidadSegunLaDuracionConfigurada() {
        ServicioTokens.TokenEmitido emitido = servicio.emitir(usuario());
        Jwt token = decodificador(SECRETO).decode(emitido.token());

        assertThat(emitido.duracionSegundos()).isEqualTo(3600L);
        assertThat(token.getExpiresAt()).isNotNull();
        assertThat(token.getIssuedAt()).isNotNull();
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofHours(1));
        assertThat(emitido.expiraEn()).isAfter(Instant.now());
    }

    @Test
    void rechazaUnTokenFirmadoConOtroSecreto() {
        String token = servicio.emitir(usuario()).token();

        assertThatThrownBy(() -> decodificador(OTRO_SECRETO).decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rechazaUnTokenManipulado() {
        String token = servicio.emitir(usuario()).token();
        String manipulado = token.substring(0, token.length() - 2)
                + (token.endsWith("aa") ? "bb" : "aa");

        assertThatThrownBy(() -> decodificador(SECRETO).decode(manipulado))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void exigeUnSecretoSuficientementeLargo() {
        assertThatThrownBy(() -> new JwtProperties("corto", "caminando", Duration.ofHours(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("caminando.seguridad.jwt.secreto");
    }
}
