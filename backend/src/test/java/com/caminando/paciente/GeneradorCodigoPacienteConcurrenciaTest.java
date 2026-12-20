package com.caminando.paciente;

import static org.assertj.core.api.Assertions.assertThat;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.historiaclinica.repository.HistoriaClinicaRepository;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.service.ServicioPaciente;
import com.caminando.paciente.web.PacienteDetalle;
import com.caminando.paciente.web.SolicitudRegistrarPaciente;
import com.caminando.security.RolSistema;
import com.caminando.security.UsuarioAutenticado;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Dos altas simultaneas en la misma sede no pueden compartir correlativo
 * (ADR-050, ADR-065).
 *
 * <p>No es transaccional a proposito: el bloqueo de la fila de la sede solo se
 * puede observar con transacciones reales que confirman.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainerConfig.class)
class GeneradorCodigoPacienteConcurrenciaTest {

    private static final String CODIGO_SEDE = "CC-TEST";

    @Autowired
    private ServicioPaciente servicio;

    @Autowired
    private SedeRepository sedes;

    @Autowired
    private PacienteRepository pacientes;

    @Autowired
    private HistoriaClinicaRepository historias;

    private Long idSede;

    @BeforeEach
    void prepararSede() {
        idSede = sedes.save(new Sede("Concurrencia", CODIGO_SEDE)).getId();
    }

    @AfterEach
    void limpiar() {
        // Esta prueba confirma sus transacciones, asi que retira lo que ha creado.
        // La historia clinica se borra antes que el paciente: el alta la abre
        // siempre y apunta a el (ADR-038).
        List<Paciente> creados = pacientes.findAll().stream()
                .filter(paciente -> paciente.getCodigo().startsWith(CODIGO_SEDE))
                .toList();
        creados.forEach(paciente ->
                historias.findConPacienteByPacienteId(paciente.getId()).ifPresent(historias::delete));
        pacientes.deleteAll(creados);
        sedes.deleteById(idSede);
        SecurityContextHolder.clearContext();
    }

    @Test
    void dosAltasSimultaneasEnLaMismaSedeRecibenCorrelativosDistintos() throws Exception {
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            Callable<String> alta = () -> {
                autenticarComoAdministrador();
                salida.await(5, TimeUnit.SECONDS);
                PacienteDetalle creado = servicio.registrar(new SolicitudRegistrarPaciente(
                        idSede, null, null, null, null, null, null, null, null, null, null));
                return creado.codigo();
            };

            Future<String> primero = hilos.submit(alta);
            Future<String> segundo = hilos.submit(alta);
            salida.countDown();

            List<String> codigos = List.of(primero.get(20, TimeUnit.SECONDS), segundo.get(20, TimeUnit.SECONDS));

            assertThat(codigos).containsExactlyInAnyOrder(CODIGO_SEDE + "-000001", CODIGO_SEDE + "-000002");
            assertThat(sedes.findById(idSede).orElseThrow().getCorrelativoPaciente()).isEqualTo(2);
        } finally {
            hilos.shutdownNow();
        }
    }

    /** El Administrador puede registrar en cualquier sede (ADR-055). */
    private static void autenticarComoAdministrador() {
        UsuarioAutenticado administrador = new UsuarioAutenticado(
                -1L,
                "administrador.concurrencia",
                "Administrador de pruebas",
                "sin-hash",
                true,
                List.of(RolSistema.ADMINISTRADOR.nombre()),
                List.of(),
                List.of());
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(
                        administrador, null, administrador.getAuthorities()));
    }
}
