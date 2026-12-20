package com.caminando.security.web;

import com.caminando.common.web.CodigosError;
import com.caminando.config.LimitePeticionesProperties;
import com.caminando.security.LimitadorPeticiones;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Aplica el limite de peticiones por IP a la API (ADR-137):
 * un cupo estricto para el inicio de sesion y otro amplio para todo lo demas.
 * Pasado el cupo responde 429 con {@code Retry-After} hasta el minuto
 * siguiente.
 *
 * <p>La IP es la del cliente real: en produccion la API esta detras de Caddy,
 * que fija {@code X-Forwarded-For}, y Tomcat la lee con
 * {@code server.forward-headers-strategy=native}. El backend no se publica
 * fuera de la red de Docker, asi que nadie puede saltarse a Caddy.
 */
public class FiltroLimitePeticiones extends OncePerRequestFilter {

    static final String RUTA_LOGIN = "/api/auth/login";

    private final LimitadorPeticiones limitador;
    private final LimitePeticionesProperties limites;
    private final EscritorRespuestaError escritor;

    public FiltroLimitePeticiones(
            LimitadorPeticiones limitador, LimitePeticionesProperties limites, EscritorRespuestaError escritor) {
        this.limitador = limitador;
        this.limites = limites;
        this.escritor = escritor;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest peticion) {
        return !limites.habilitado()
                || !peticion.getRequestURI().startsWith("/api/")
                || HttpMethod.OPTIONS.matches(peticion.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        String ip = peticion.getRemoteAddr();
        long esperar = limitador.registrar("general:" + ip, limites.generalPorMinuto());
        if (esperar == 0 && esLogin(peticion)) {
            esperar = limitador.registrar("login:" + ip, limites.inicioSesionPorMinuto());
        }
        if (esperar > 0) {
            respuesta.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(esperar));
            escritor.escribir(
                    peticion,
                    respuesta,
                    HttpStatus.TOO_MANY_REQUESTS,
                    CodigosError.DEMASIADAS_PETICIONES,
                    "Demasiadas peticiones desde esta conexión. Espera un momento y vuelve a intentarlo.");
            return;
        }
        cadena.doFilter(peticion, respuesta);
    }

    private static boolean esLogin(HttpServletRequest peticion) {
        return HttpMethod.POST.matches(peticion.getMethod()) && RUTA_LOGIN.equals(peticion.getRequestURI());
    }
}
