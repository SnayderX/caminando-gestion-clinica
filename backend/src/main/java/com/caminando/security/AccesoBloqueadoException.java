package com.caminando.security;

/**
 * Cinco fallos seguidos: el acceso queda bloqueado 15 minutos (decision del
 * 2026-12-12). Mientras dure, ni la contrasena correcta entra, para que el
 * bloqueo no sirva de oraculo.
 */
public class AccesoBloqueadoException extends RuntimeException {

    private final long minutos;

    public AccesoBloqueadoException(long minutos) {
        super("Demasiados intentos fallidos. Por seguridad, el acceso está bloqueado: vuelve a intentarlo en "
                + minutos + (minutos == 1 ? " minuto." : " minutos."));
        this.minutos = minutos;
    }

    public long getMinutos() {
        return minutos;
    }
}
