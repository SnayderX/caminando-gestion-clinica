package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.caminando.PostgresTestcontainerConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Lanzar muchos intentos a la vez no da mas de cinco oportunidades (decision
 * del 2026-12-12): la fila del identificador se bloquea y los intentos van de
 * uno en uno. Sin transaccion de prueba, para que cada peticion confirme la
 * suya como en produccion; la fila se borra al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestcontainerConfig.class)
class LimiteIntentosAccesoConcurrenciaIntegracionTest {

    private static final String IDENTIFICADOR = "ataque.concurrente";
    private static final int PETICIONES = 20;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void limpiar() {
        jdbc.update("delete from intento_acceso where identificador = ?", IDENTIFICADOR);
    }

    @Test
    void veinteIntentosALaVezSoloDanCincoOportunidades() throws Exception {
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(PETICIONES);
        try {
            List<Future<Integer>> respuestas = new ArrayList<>();
            for (int i = 0; i < PETICIONES; i++) {
                Callable<Integer> intento = () -> {
                    salida.await();
                    return mockMvc.perform(post("/api/auth/login")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"identificadorAcceso\": \"" + IDENTIFICADOR
                                            + "\", \"contrasena\": \"adivinanza\"}"))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                respuestas.add(hilos.submit(intento));
            }
            salida.countDown();

            int noAutorizadas = 0;
            int bloqueadas = 0;
            for (Future<Integer> respuesta : respuestas) {
                int estado = respuesta.get();
                if (estado == 401) {
                    noAutorizadas++;
                } else if (estado == 429) {
                    bloqueadas++;
                }
            }
            // Cuatro avisan los intentos que quedan; el quinto bloquea y el resto encuentra el bloqueo.
            assertThat(noAutorizadas).isEqualTo(IntentoAcceso.MAXIMO_FALLIDOS - 1);
            assertThat(bloqueadas).isEqualTo(PETICIONES - noAutorizadas);
        } finally {
            hilos.shutdownNow();
        }
        Integer fallidos = jdbc.queryForObject(
                "select fallidos from intento_acceso where identificador = ?", Integer.class, IDENTIFICADOR);
        assertThat(fallidos).isEqualTo(IntentoAcceso.MAXIMO_FALLIDOS);
    }
}
