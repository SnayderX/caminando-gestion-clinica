package com.caminando;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caminando.atencion.domain.Atencion;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.paciente.domain.Paciente;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Permiso;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.PersistenceException;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Pruebas de persistencia del nucleo aprobado sobre PostgreSQL real.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestcontainerConfig.class)
class ModeloPersistenciaTest {

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void persisteSedeConMarcasDeAuditoria() {
        Sede sede = entityManager.persistFlushFind(new Sede("América", "AM-TEST"));

        assertThat(sede.getId()).isNotNull();
        assertThat(sede.getCodigo()).isEqualTo("AM-TEST");
        assertThat(sede.getCorrelativoPaciente()).isZero();
        assertThat(sede.getCreatedAt()).isNotNull();
        assertThat(sede.getUpdatedAt()).isNotNull();
    }

    @Test
    void rechazaSedesConCodigoDuplicado() {
        entityManager.persist(new Sede("América", "AM-TEST"));
        entityManager.flush();

        assertThatThrownBy(() -> {
            entityManager.persist(new Sede("América duplicada", "AM-TEST"));
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void asociaUsuarioConVariosRolesYVariasSedes() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Sede kids = entityManager.persist(new Sede("Kids", "KI-TEST"));
        Rol recepcion = entityManager.persist(new Rol("Recepción"));
        Rol caja = entityManager.persist(new Rol("Caja"));

        Usuario usuario = new Usuario("recepcion.am", "hash-no-reversible", true);
        usuario.getRoles().add(recepcion);
        usuario.getRoles().add(caja);
        usuario.getSedes().add(america);
        usuario.getSedes().add(kids);
        entityManager.persist(usuario);
        entityManager.flush();
        entityManager.clear();

        Usuario recuperado = entityManager.find(Usuario.class, usuario.getId());
        assertThat(recuperado.getRoles()).hasSize(2);
        assertThat(recuperado.getSedes()).hasSize(2);
        assertThat(recuperado.isActivo()).isTrue();
        assertThat(recuperado.getContrasenaHash()).isEqualTo("hash-no-reversible");
    }

    @Test
    void asociaRolConPermisos() {
        Permiso leerPaciente = entityManager.persist(new Permiso("PACIENTE_LEER"));
        Permiso crearPaciente = entityManager.persist(new Permiso("PACIENTE_CREAR"));

        Rol recepcion = new Rol("Recepción");
        recepcion.getPermisos().add(leerPaciente);
        recepcion.getPermisos().add(crearPaciente);
        entityManager.persist(recepcion);
        entityManager.flush();
        entityManager.clear();

        Rol recuperado = entityManager.find(Rol.class, recepcion.getId());
        assertThat(recuperado.getPermisos()).hasSize(2);
    }

    /** Especialidad del catalogo sembrado por la migracion V9 (ADR-060). */
    private Especialidad especialidadSembrada(String nombre) {
        return entityManager
                .getEntityManager()
                .createQuery("select e from Especialidad e where e.nombre = :nombre", Especialidad.class)
                .setParameter("nombre", nombre)
                .getSingleResult();
    }

    @Test
    void especialistaTrabajaEnVariasSedesYTieneVariasEspecialidades() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Sede larco = entityManager.persist(new Sede("Larco", "LA-TEST"));
        // El catalogo lo siembra V9 (ADR-060) y esta cerrado a estas dos: aqui se
        // busca, no se crea. Crearlas de nuevo viola uq_especialidad_nombre.
        Especialidad podologia = especialidadSembrada("Podología");
        Especialidad fisioterapia = especialidadSembrada("Terapia general");

        Usuario cuentaEspecialista = entityManager.persist(new Usuario("podologo.sedes", "hash", true));
        Especialista especialista = new Especialista(cuentaEspecialista);
        especialista.getSedes().add(america);
        especialista.getSedes().add(larco);
        especialista.getEspecialidades().add(podologia);
        especialista.getEspecialidades().add(fisioterapia);
        entityManager.persist(especialista);
        entityManager.flush();
        entityManager.clear();

        Especialista recuperado = entityManager.find(Especialista.class, especialista.getId());
        assertThat(recuperado.getSedes()).hasSize(2);
        assertThat(recuperado.getEspecialidades()).hasSize(2);
    }

    @Test
    void elEspecialistaExigeUnaCuenta() {
        // ADR-090 sustituye a ADR-061: el vinculo dejo de ser opcional porque un
        // especialista sin cuenta no era identificable en pantalla.
        Usuario cuenta = entityManager.persist(new Usuario("podologo.exige", "hash", true));
        Especialista conCuenta = entityManager.persistFlushFind(new Especialista(cuenta));

        assertThat(conCuenta.getUsuario()).isNotNull();
        assertThat(conCuenta.getNombre()).isEqualTo("podologo.exige");
    }

    @Test
    void elEspecialistaPuedeVincularseAUnUsuario() {
        Usuario usuario = entityManager.persist(new Usuario("podologo.am", "hash", true));

        Especialista especialista = new Especialista(usuario);
        entityManager.persist(especialista);
        entityManager.flush();
        entityManager.clear();

        Especialista recuperado = entityManager.find(Especialista.class, especialista.getId());
        assertThat(recuperado.getUsuario().getIdentificadorAcceso()).isEqualTo("podologo.am");
    }

    @Test
    void dosEspecialistasNoCompartenLaMismaCuenta() {
        Usuario usuario = entityManager.persist(new Usuario("podologo.am", "hash", true));

        Especialista primero = new Especialista(usuario);
        entityManager.persist(primero);
        entityManager.flush();

        Especialista segundo = new Especialista(usuario);

        assertThatThrownBy(() -> {
            entityManager.persist(segundo);
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void persistePacienteConSedeDeRegistro() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));

        Paciente paciente = new Paciente("AM-000001", america);
        paciente.setNombres("Nombre");
        paciente.setApellidos("Apellido");
        paciente.setDni("00000000");
        paciente.setDomicilio("Domicilio");
        paciente.setTelefono("000000");
        paciente.setCelular("900000000");
        paciente.setEmail("paciente@example.com");
        paciente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        entityManager.persist(paciente);
        entityManager.flush();
        entityManager.clear();

        Paciente recuperado = entityManager.find(Paciente.class, paciente.getId());
        assertThat(recuperado.getCodigo()).isEqualTo("AM-000001");
        assertThat(recuperado.getSedeRegistro().getCodigo()).isEqualTo("AM-TEST");
        assertThat(recuperado.getFechaNacimiento()).isEqualTo(LocalDate.of(1990, 1, 1));
    }

    @Test
    void rechazaPacientesConCodigoDuplicado() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        entityManager.persist(new Paciente("AM-000001", america));
        entityManager.flush();

        assertThatThrownBy(() -> {
            entityManager.persist(new Paciente("AM-000001", america));
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void persisteLaHistoriaClinicaDelPaciente() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Paciente paciente = entityManager.persist(new Paciente("AM-000001", america));

        HistoriaClinica historia = new HistoriaClinica(paciente);
        entityManager.persist(historia);
        entityManager.flush();
        entityManager.clear();

        HistoriaClinica recuperada = entityManager.find(HistoriaClinica.class, historia.getId());
        assertThat(recuperada.getPaciente().getCodigo()).isEqualTo("AM-000001");
        assertThat(recuperada.getCreatedAt()).isNotNull();
    }

    /** Un paciente no puede tener dos historias clinicas (ADR-038). */
    @Test
    void rechazaUnaSegundaHistoriaClinicaParaElMismoPaciente() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Paciente paciente = entityManager.persist(new Paciente("AM-000001", america));
        entityManager.persist(new HistoriaClinica(paciente));
        entityManager.flush();

        assertThatThrownBy(() -> {
            entityManager.persist(new HistoriaClinica(paciente));
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void persisteUnaCitaDisponibleSinPaciente() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Especialista especialista = entityManager.persist(
                new Especialista(entityManager.persist(new Usuario("podologo.disponible", "hash", true))));
        Instant inicio = Instant.parse("2026-01-05T14:00:00Z");

        Cita cita = new Cita(america, especialista, null, inicio, 30, EstadoCita.DISPONIBLE, null);
        entityManager.persist(cita);
        entityManager.flush();
        entityManager.clear();

        Cita recuperada = entityManager.find(Cita.class, cita.getId());
        assertThat(recuperada.getPaciente()).isNull();
        assertThat(recuperada.getFechaHoraFin()).isEqualTo(inicio.plusSeconds(30 * 60L));
        assertThat(recuperada.getEstado()).isEqualTo(EstadoCita.DISPONIBLE);
    }

    @Test
    void persisteLaAtencionDeUnaCita() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Especialista especialista = entityManager.persist(
                new Especialista(entityManager.persist(new Usuario("podologo.atencion", "hash", true))));
        Paciente paciente = entityManager.persist(new Paciente("AM-000001", america));
        Cita cita = entityManager.persist(new Cita(
                america, especialista, paciente, Instant.parse("2026-01-05T14:00:00Z"), 30, EstadoCita.ATENDIDO, null));

        Atencion atencion = new Atencion(cita, "Sin novedad.");
        entityManager.persist(atencion);
        entityManager.flush();
        entityManager.clear();

        Atencion recuperada = entityManager.find(Atencion.class, atencion.getId());
        assertThat(recuperada.getCita().getId()).isEqualTo(cita.getId());
        assertThat(recuperada.getObservacion()).isEqualTo("Sin novedad.");
    }

    /** Una cita no puede tener dos atenciones (ADR-037). */
    @Test
    void rechazaUnaSegundaAtencionParaLaMismaCita() {
        Sede america = entityManager.persist(new Sede("América", "AM-TEST"));
        Especialista especialista = entityManager.persist(
                new Especialista(entityManager.persist(new Usuario("podologo.segunda", "hash", true))));
        Cita cita = entityManager.persist(new Cita(
                america, especialista, null, Instant.parse("2026-01-05T14:00:00Z"), 30, EstadoCita.ATENDIDO, null));
        entityManager.persist(new Atencion(cita, null));
        entityManager.flush();

        assertThatThrownBy(() -> {
            entityManager.persist(new Atencion(cita, "otra"));
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }
}
