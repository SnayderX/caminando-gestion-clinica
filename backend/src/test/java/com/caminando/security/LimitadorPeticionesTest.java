package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Ventanas fijas de un minuto por clave (ADR-137). */
class LimitadorPeticionesTest {

    private static final Instant INICIO = Instant.parse("2026-12-13T10:00:15Z");

    private final RelojMovil reloj = new RelojMovil(INICIO);
    private final LimitadorPeticiones limitador = new LimitadorPeticiones(reloj);

    @Test
    void dejaPasarHastaElCupoYDespuesDiceCuantoEsperar() {
        for (int i = 0; i < 3; i++) {
            assertThat(limitador.registrar("ip-a", 3)).isZero();
        }

        // Quedan 45 s para el minuto siguiente.
        assertThat(limitador.registrar("ip-a", 3)).isEqualTo(45);
    }

    @Test
    void cadaClaveTieneSuPropioCupo() {
        limitador.registrar("ip-a", 1);

        assertThat(limitador.registrar("ip-a", 1)).isPositive();
        assertThat(limitador.registrar("ip-b", 1)).isZero();
    }

    @Test
    void elMinutoSiguienteDevuelveElCupoYOlvidaLasClavesViejas() {
        limitador.registrar("ip-a", 1);
        limitador.registrar("ip-b", 1);
        assertThat(limitador.registrar("ip-a", 1)).isPositive();

        reloj.ahora = INICIO.plusSeconds(60);

        assertThat(limitador.registrar("ip-a", 1)).isZero();
        assertThat(limitador.clavesEnMemoria()).isEqualTo(1);
    }

    private static final class RelojMovil extends Clock {

        private Instant ahora;

        private RelojMovil(Instant ahora) {
            this.ahora = ahora;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
