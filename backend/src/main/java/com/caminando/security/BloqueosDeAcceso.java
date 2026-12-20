package com.caminando.security;

import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * El bloqueo por intentos fallidos (decision del 2026-12-12) visto desde la
 * gestion de usuarios: si una cuenta esta bloqueada y devolverle sus intentos.
 */
@Component
public class BloqueosDeAcceso {

    private final IntentoAccesoRepository intentos;

    public BloqueosDeAcceso(IntentoAccesoRepository intentos) {
        this.intentos = intentos;
    }

    /** Hasta cuando esta bloqueado; vacio si no lo esta. */
    public Optional<Instant> bloqueadoHasta(String identificadorAcceso) {
        return intentos.bloqueoVigente(IntentoAcceso.clave(identificadorAcceso), Instant.now());
    }

    /** Le devuelve los cinco intentos. */
    public void desbloquear(String identificadorAcceso) {
        intentos.deleteById(IntentoAcceso.clave(identificadorAcceso));
    }
}
