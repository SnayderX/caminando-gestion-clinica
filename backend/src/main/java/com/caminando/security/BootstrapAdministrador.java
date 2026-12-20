package com.caminando.security;

import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea el primer Administrador a partir de variables de entorno (ADR-058).
 *
 * <p>Solo actua cuando la tabla de usuarios esta vacia: en cuanto exista
 * cualquier usuario, la gestion de cuentas corresponde a la aplicacion. La
 * contrasena se almacena unicamente como hash y no se registra en los logs.
 *
 * <p>El Administrador no se asocia a ninguna sede: su acceso no depende de
 * {@code usuario_sede} (ADR-055).
 */
@Component
public class BootstrapAdministrador implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdministrador.class);

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapProperties propiedades;

    public BootstrapAdministrador(
            UsuarioRepository usuarios,
            RolRepository roles,
            PasswordEncoder passwordEncoder,
            BootstrapProperties propiedades) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.propiedades = propiedades;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        crearAdministradorInicialSiProcede();
    }

    /**
     * @return el usuario creado, o {@code null} si no procedia crearlo
     */
    @Transactional
    public Usuario crearAdministradorInicialSiProcede() {
        if (usuarios.count() > 0) {
            return null;
        }
        if (!propiedades.estaConfigurado()) {
            log.warn(
                    "No hay usuarios y el Administrador inicial no está configurado; "
                            + "defina caminando.seguridad.bootstrap.identificador-acceso y .contrasena "
                            + "para crearlo.");
            return null;
        }

        Rol administrador = roles.findByNombre(RolSistema.ADMINISTRADOR.nombre())
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el rol " + RolSistema.ADMINISTRADOR.nombre()
                                + "; revise las migraciones de datos iniciales."));

        Usuario usuario = new Usuario(
                propiedades.identificadorAcceso().trim(),
                passwordEncoder.encode(propiedades.contrasena()),
                true);
        usuario.getRoles().add(administrador);
        Usuario creado = usuarios.save(usuario);

        log.info(
                "Administrador inicial creado con identificador de acceso '{}'. "
                        + "Cambie su contraseña tras el primer acceso.",
                creado.getIdentificadorAcceso());
        return creado;
    }
}
