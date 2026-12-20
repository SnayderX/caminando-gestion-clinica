package com.caminando;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Arranca el contexto completo contra PostgreSQL: aplica las migraciones de
 * Flyway y valida que el mapeo JPA coincida con el esquema migrado.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainerConfig.class)
class CaminandoApplicationTests {

    @Test
    void contextLoads() {
        // El contexto solo arranca si Flyway migra y Hibernate valida el mapeo.
    }
}
