package com.caminando.security;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cuenta peticiones por clave (tipo de limite + IP) en ventanas fijas de un
 * minuto (ADR-137). Vive en memoria: el backend corre en un
 * solo proceso y reiniciarlo devuelve todos los cupos, que es aceptable para
 * frenar inundaciones.
 *
 * <p>Al empezar cada minuto se descartan las ventanas viejas, asi la memoria
 * no crece con las IPs que ya no escriben.
 */
public class LimitadorPeticiones {

    private static final long MINUTO_MS = 60_000;

    private final Clock reloj;
    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();
    private volatile long minutoLimpiado = -1;

    public LimitadorPeticiones(Clock reloj) {
        this.reloj = reloj;
    }

    /**
     * Anota una peticion de la clave.
     *
     * @return 0 si cabe en el cupo; si no, los segundos que faltan para el minuto siguiente
     */
    public long registrar(String clave, int cupoPorMinuto) {
        long ahora = reloj.millis();
        long minuto = ahora / MINUTO_MS;
        limpiarSiCambioElMinuto(minuto);
        Ventana ventana = ventanas.compute(clave, (k, actual) ->
                actual == null || actual.minuto != minuto ? new Ventana(minuto, 1) : new Ventana(minuto, actual.cuenta + 1));
        if (ventana.cuenta <= cupoPorMinuto) {
            return 0;
        }
        long restanteMs = (minuto + 1) * MINUTO_MS - ahora;
        return Math.max(1, (restanteMs + 999) / 1000);
    }

    /** Claves con una ventana en memoria; solo para pruebas. */
    int clavesEnMemoria() {
        return ventanas.size();
    }

    private void limpiarSiCambioElMinuto(long minuto) {
        if (minutoLimpiado != minuto) {
            minutoLimpiado = minuto;
            ventanas.values().removeIf(ventana -> ventana.minuto < minuto);
        }
    }

    private record Ventana(long minuto, int cuenta) {}
}
