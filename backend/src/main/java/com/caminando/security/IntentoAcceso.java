package com.caminando.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * Los fallos de inicio de sesion seguidos de un identificador (decision del
 * 2026-12-12): al quinto, el acceso queda bloqueado 15 minutos. Pasado el
 * bloqueo, o 15 minutos sin fallar, vuelve a tener los cinco intentos.
 *
 * <p>La clave es lo que se escribio, exista o no la cuenta, para que el aviso
 * no revele que usuarios existen.
 */
@Entity
@Table(name = "intento_acceso")
public class IntentoAcceso {

    public static final int MAXIMO_FALLIDOS = 5;
    public static final Duration BLOQUEO = Duration.ofMinutes(15);

    @Id
    @Column(name = "identificador")
    private String identificador;

    @Column(name = "fallidos", nullable = false)
    private int fallidos;

    @Column(name = "ultimo_fallo")
    private Instant ultimoFallo;

    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;

    protected IntentoAcceso() {
        // JPA.
    }

    /** {@code Admin } y {@code admin} cuentan juntos: probar mayusculas no da intentos nuevos. */
    public static String clave(String identificadorAcceso) {
        return identificadorAcceso == null ? "" : identificadorAcceso.trim().toLowerCase(Locale.ROOT);
    }

    public boolean estaBloqueado(Instant ahora) {
        return bloqueadoHasta != null && ahora.isBefore(bloqueadoHasta);
    }

    /** Minutos que faltan, redondeados hacia arriba: «1 minuto» aunque queden segundos. */
    public long minutosDeBloqueo(Instant ahora) {
        long segundos = Duration.between(ahora, bloqueadoHasta).toSeconds();
        return Math.max(1, (segundos + 59) / 60);
    }

    /**
     * Cuenta un fallo y devuelve los intentos que quedan; cero si con este
     * queda bloqueado.
     */
    public int registrarFallo(Instant ahora) {
        boolean bloqueoCumplido = bloqueadoHasta != null && !ahora.isBefore(bloqueadoHasta);
        boolean fallosViejos = ultimoFallo != null && !ahora.isBefore(ultimoFallo.plus(BLOQUEO));
        if (bloqueoCumplido || fallosViejos) {
            fallidos = 0;
            bloqueadoHasta = null;
        }
        fallidos++;
        ultimoFallo = ahora;
        if (fallidos >= MAXIMO_FALLIDOS) {
            bloqueadoHasta = ahora.plus(BLOQUEO);
            return 0;
        }
        return MAXIMO_FALLIDOS - fallidos;
    }

    public String getIdentificador() {
        return identificador;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }
}
