package com.caminando.security;

import java.time.Instant;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Login: valida las credenciales y emite el token de acceso.
 *
 * <p>La contrasena se compara contra el hash almacenado; el sistema nunca
 * guarda ni recibe la contrasena en claro mas alla de la peticion de login
 * (ADR-047).
 *
 * <p>Cinco fallos seguidos bloquean el identificador 15 minutos (decision del
 * 2026-12-12, {@link IntentoAcceso}). Cada intento corre en una transaccion
 * que bloquea la fila de su identificador: los intentos simultaneos esperan
 * su turno y no se saltan el limite.
 */
@Service
public class ServicioAutenticacion {

    private final AuthenticationManager gestorAutenticacion;
    private final ServicioTokens tokens;
    private final IntentoAccesoRepository intentos;
    private final TransactionTemplate transaccion;

    public ServicioAutenticacion(
            AuthenticationManager gestorAutenticacion,
            ServicioTokens tokens,
            IntentoAccesoRepository intentos,
            PlatformTransactionManager gestorTransacciones) {
        this.gestorAutenticacion = gestorAutenticacion;
        this.tokens = tokens;
        this.intentos = intentos;
        this.transaccion = new TransactionTemplate(gestorTransacciones);
    }

    /**
     * @throws AccesoBloqueadoException si el identificador esta bloqueado, o queda bloqueado con este fallo
     * @throws CredencialesInvalidasException con los intentos que quedan
     */
    public ResultadoLogin autenticar(String identificadorAcceso, String contrasena) {
        String clave = IntentoAcceso.clave(identificadorAcceso);
        Intento intento = transaccion.execute(estado -> intentar(clave, identificadorAcceso, contrasena));
        // Se lanza fuera de la transaccion: el fallo contado ya quedo confirmado.
        return switch (intento) {
            case Intento.Correcto(UsuarioAutenticado usuario) -> new ResultadoLogin(usuario, tokens.emitir(usuario));
            case Intento.Fallido(int restantes) -> throw new CredencialesInvalidasException(restantes);
            case Intento.Bloqueado(long minutos) -> throw new AccesoBloqueadoException(minutos);
        };
    }

    private Intento intentar(String clave, String identificadorAcceso, String contrasena) {
        intentos.asegurar(clave);
        IntentoAcceso registro = intentos.findParaActualizar(clave).orElseThrow();
        Instant ahora = Instant.now();
        if (registro.estaBloqueado(ahora)) {
            return new Intento.Bloqueado(registro.minutosDeBloqueo(ahora));
        }
        try {
            Authentication autenticacion = gestorAutenticacion.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(identificadorAcceso, contrasena));
            intentos.delete(registro);
            return new Intento.Correcto((UsuarioAutenticado) autenticacion.getPrincipal());
        } catch (BadCredentialsException e) {
            int restantes = registro.registrarFallo(ahora);
            intentos.olvidarCaducados(clave, ahora.minus(IntentoAcceso.BLOQUEO), ahora);
            return restantes == 0
                    ? new Intento.Bloqueado(registro.minutosDeBloqueo(ahora))
                    : new Intento.Fallido(restantes);
        }
    }

    private sealed interface Intento {
        record Correcto(UsuarioAutenticado usuario) implements Intento {}

        record Fallido(int restantes) implements Intento {}

        record Bloqueado(long minutos) implements Intento {}
    }

    public record ResultadoLogin(UsuarioAutenticado usuario, ServicioTokens.TokenEmitido token) {}
}
