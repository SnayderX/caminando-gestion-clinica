package com.caminando.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.caminando.PostgresTestcontainerConfig;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Siembra de roles iniciales (ADR-056, ADR-057) y creacion del primer
 * Administrador desde variables de entorno (ADR-058).
 *
 * <p>El contexto arranca con el bootstrap configurado y sobre una base vacia,
 * de modo que la comprobacion recae sobre el arranque real de la aplicacion.
 */
@SpringBootTest(
        properties = {
            "caminando.seguridad.bootstrap.identificador-acceso=admin.inicial",
            "caminando.seguridad.bootstrap.contrasena=" + BootstrapAdministradorTest.CONTRASENA
        })
@ActiveProfiles("test")
@Import(PostgresTestcontainerConfig.class)
class BootstrapAdministradorTest {

    static final String CONTRASENA = "administrador-inicial-1";
    private static final String IDENTIFICADOR = "admin.inicial";

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RolRepository roles;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private BootstrapAdministrador bootstrap;

    @Test
    void lasMigracionesSiembranLosRolesDelSistema() {
        // Los cuatro iniciales (V2) y el Jefe de area (V28, ADR-123).
        assertThat(roles.findAll())
                .extracting(Rol::getNombre)
                .containsExactlyInAnyOrder("ADMINISTRADOR", "RECEPCION", "ESPECIALISTA", "CAJA", "JEFE_AREA");
    }

    @Test
    void creaElAdministradorInicialAlArrancarConLaBaseVacia() {
        Usuario administrador =
                usuarios.findConAutorizacionByIdentificadorAcceso(IDENTIFICADOR).orElseThrow();

        assertThat(administrador.isActivo()).isTrue();
        assertThat(administrador.getRoles()).extracting(Rol::getNombre).containsExactly("ADMINISTRADOR");
        // El Administrador no depende de usuario_sede (ADR-055).
        assertThat(administrador.getSedes()).isEmpty();
    }

    @Test
    void almacenaLaContrasenaDelAdministradorSoloComoHash() {
        Usuario administrador =
                usuarios.findConAutorizacionByIdentificadorAcceso(IDENTIFICADOR).orElseThrow();

        assertThat(administrador.getContrasenaHash()).isNotEqualTo(CONTRASENA);
        assertThat(administrador.getContrasenaHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches(CONTRASENA, administrador.getContrasenaHash())).isTrue();
    }

    @Test
    void noVuelveACrearloCuandoYaExisteAlgunUsuario() {
        List<Usuario> antes = usuarios.findAll();

        assertThat(bootstrap.crearAdministradorInicialSiProcede()).isNull();
        assertThat(usuarios.findAll()).hasSameSizeAs(antes);
    }
}
