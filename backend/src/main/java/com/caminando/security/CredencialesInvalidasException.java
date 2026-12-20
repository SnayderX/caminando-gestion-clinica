package com.caminando.security;

/**
 * Identificador o contrasena incorrectos, con los intentos que quedan antes
 * del bloqueo (decision del 2026-12-12). El mensaje es el mismo exista o no la
 * cuenta.
 */
public class CredencialesInvalidasException extends RuntimeException {

    private final int intentosRestantes;

    public CredencialesInvalidasException(int intentosRestantes) {
        super(mensaje(intentosRestantes));
        this.intentosRestantes = intentosRestantes;
    }

    public int getIntentosRestantes() {
        return intentosRestantes;
    }

    private static String mensaje(int restantes) {
        String base = "Usuario o contraseña incorrectos. ";
        if (restantes == 1) {
            return base + "Te queda 1 intento: si fallas, el acceso se bloquea "
                    + IntentoAcceso.BLOQUEO.toMinutes() + " minutos.";
        }
        return base + "Te quedan " + restantes + " intentos.";
    }
}
