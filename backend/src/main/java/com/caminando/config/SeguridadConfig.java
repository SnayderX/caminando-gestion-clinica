package com.caminando.config;

import com.caminando.security.BootstrapProperties;
import com.caminando.security.ConversorJwtAUsuario;
import com.caminando.security.JwtProperties;
import com.caminando.security.LimitadorPeticiones;
import com.caminando.security.UsuarioAutenticadoService;
import com.caminando.security.web.EscritorRespuestaError;
import com.caminando.security.web.FiltroLimitePeticiones;
import com.caminando.security.web.ManejadorAccesoDenegado;
import com.caminando.security.web.PuntoEntradaNoAutenticado;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Configuracion de seguridad del backend: autenticacion con Spring Security y
 * JWT, autorizacion por rol y CORS para el frontend (ADR-026).
 *
 * <p>La API es sin estado: no hay sesion de servidor y cada peticion se
 * autentica con el token. Aqui solo se declara que el login es publico y que
 * el resto de la API exige autenticacion; la matriz fija de permisos por rol
 * (RF-21, ADR-117) se declara controlador por controlador con seguridad a
 * nivel de metodo, ya habilitada aqui.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({
    JwtProperties.class, CorsProperties.class, BootstrapProperties.class, LimitePeticionesProperties.class
})
public class SeguridadConfig {

    private static final String ALGORITMO_CLAVE = "HmacSHA256";

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Formato con prefijo ({bcrypt}...): permite migrar el algoritmo sin
        // invalidar los hashes existentes.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            UsuarioAutenticadoService usuarios, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(proveedor);
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties propiedades) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveDe(propiedades)));
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtProperties propiedades) {
        // Se fija el algoritmo esperado para no aceptar tokens firmados de otro
        // modo.
        return NimbusJwtDecoder.withSecretKey(claveDe(propiedades))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties propiedades) {
        CorsConfiguration configuracion = new CorsConfiguration();
        configuracion.setAllowedOrigins(propiedades.origenesPermitidos());
        configuracion.setAllowedMethods(
                List.of(
                        HttpMethod.GET.name(),
                        HttpMethod.POST.name(),
                        HttpMethod.PUT.name(),
                        HttpMethod.PATCH.name(),
                        HttpMethod.DELETE.name(),
                        HttpMethod.OPTIONS.name()));
        configuracion.setAllowedHeaders(
                List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT));
        // El token viaja en la cabecera Authorization, no en cookies.
        configuracion.setAllowCredentials(false);
        configuracion.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", configuracion);
        return fuente;
    }

    @Bean
    public LimitadorPeticiones limitadorPeticiones() {
        return new LimitadorPeticiones(Clock.systemUTC());
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ConversorJwtAUsuario conversor,
            PuntoEntradaNoAutenticado puntoEntrada,
            ManejadorAccesoDenegado manejadorAccesoDenegado,
            LimitadorPeticiones limitador,
            LimitePeticionesProperties limites,
            EscritorRespuestaError escritor)
            throws Exception {
        return http.cors(Customizer.withDefaults())
                // Limite por IP (ADR-137) tras CORS, para que el
                // navegador pueda leer el 429, y antes de autenticar.
                .addFilterAfter(new FiltroLimitePeticiones(limitador, limites, escritor), CorsFilter.class)
                // API sin estado y con token en cabecera: no aplica proteccion CSRF
                // basada en sesion.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(peticiones -> peticiones
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(recursos -> recursos
                        .authenticationEntryPoint(puntoEntrada)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversor)))
                .exceptionHandling(excepciones -> excepciones
                        .authenticationEntryPoint(puntoEntrada)
                        .accessDeniedHandler(manejadorAccesoDenegado))
                .build();
    }

    private static SecretKey claveDe(JwtProperties propiedades) {
        return new SecretKeySpec(
                propiedades.secreto().getBytes(StandardCharsets.UTF_8), ALGORITMO_CLAVE);
    }
}
