package com.caminando.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caminando.PostgresTestcontainerConfig;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Limite de peticiones por IP (ADR-137): pasado el cupo, 429
 * con Retry-After, sin afectar a otras IPs. Cada prueba usa IPs propias porque
 * el limitador vive en memoria durante todo el contexto.
 */
@SpringBootTest(properties = {
    "caminando.seguridad.limite-peticiones.habilitado=true",
    "caminando.seguridad.limite-peticiones.inicio-sesion-por-minuto=3",
    "caminando.seguridad.limite-peticiones.general-por-minuto=5"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Import({PostgresTestcontainerConfig.class, LimitePeticionesIntegracionTest.HoraFija.class})
class LimitePeticionesIntegracionTest {

    /**
     * Las ventanas son minutos de reloj: con la hora real, si las peticiones de
     * una prueba caian a caballo de dos minutos el cupo se reiniciaba y la
     * prueba fallaba de vez en cuando (CI del 2026-12-15). Con la hora fija
     * todas caen en el mismo minuto.
     */
    @TestConfiguration
    static class HoraFija {
        @Bean
        @Primary
        LimitadorPeticiones limitadorConHoraFija() {
            return new LimitadorPeticiones(Clock.fixed(Instant.parse("2026-03-10T10:00:30Z"), ZoneOffset.UTC));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void elInicioDeSesionTieneSuCupoPorIp() throws Exception {
        for (int i = 0; i < 3; i++) {
            login("10.0.0.1", "fantasma" + i).andExpect(status().isUnauthorized());
        }

        login("10.0.0.1", "fantasma3")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.codigo").value("demasiadas_peticiones"));
        login("10.0.0.2", "fantasma4").andExpect(status().isUnauthorized());
    }

    @Test
    void elRestoDeLaApiTieneUnCupoGeneralPorIp() throws Exception {
        for (int i = 0; i < 5; i++) {
            yo("10.0.1.1").andExpect(status().isUnauthorized());
        }

        yo("10.0.1.1")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codigo").value("demasiadas_peticiones"));
        yo("10.0.1.2").andExpect(status().isUnauthorized());
    }

    @Test
    void lasRutasFueraDeLaApiNoCuentan() throws Exception {
        for (int i = 0; i < 8; i++) {
            mockMvc.perform(get("/no-api").with(ip("10.0.2.1")));
        }

        yo("10.0.2.1").andExpect(status().isUnauthorized());
    }

    private ResultActions login(String ip, String usuario) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .with(ip(ip))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identificadorAcceso\":\"" + usuario + "\",\"contrasena\":\"x\"}"));
    }

    private ResultActions yo(String ip) throws Exception {
        return mockMvc.perform(get("/api/auth/yo").with(ip(ip)));
    }

    private static RequestPostProcessor ip(String ip) {
        return peticion -> {
            peticion.setRemoteAddr(ip);
            return peticion;
        };
    }
}
