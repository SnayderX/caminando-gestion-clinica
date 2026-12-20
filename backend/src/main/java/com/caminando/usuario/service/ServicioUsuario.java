package com.caminando.usuario.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.security.AccesoSedeDenegadoException;
import com.caminando.security.BloqueosDeAcceso;
import com.caminando.security.ContextoSeguridad;
import com.caminando.security.RolSistema;
import com.caminando.security.UsuarioAutenticado;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.mapper.UsuarioMapper;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import com.caminando.usuario.web.SolicitudCambiarContrasena;
import com.caminando.usuario.web.SolicitudCrearUsuario;
import com.caminando.usuario.web.SolicitudEditarUsuario;
import com.caminando.usuario.web.SolicitudRestablecerContrasena;
import com.caminando.usuario.web.UsuarioDetalle;
import com.caminando.usuario.web.UsuarioResumen;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion de cuentas de usuario (CU-02, RF-01, RF-03). La ejecutan el
 * Administrador (RB-17) y el Jefe de area (ADR-123); esa regla se declara en
 * {@code UsuarioController}.
 *
 * <p>El Jefe de area, solo en su sede: ve las cuentas que la tienen (no la
 * del Administrador), gestiona las que no son de administracion, solo pone o
 * quita su propia sede y solo activa o desactiva a quien trabaja unicamente
 * en ella, porque desactivar afecta a todas sus sedes; por lo mismo, en una
 * cuenta compartida con otra sede no cambia los roles ni restablece la
 * contrasena. No crea ni asigna los roles Administrador ni Jefe de area.
 *
 * <p>La matriz de permisos por rol (RF-21) es fija en codigo (ADR-117), no
 * configurable por cuenta: aqui solo se asignan los roles ya existentes
 * (ADR-049) a una cuenta.
 *
 * <p>Contrasenas (ADR-113): cada persona cambia la suya dando la actual, y el
 * Administrador restablece la de cualquier cuenta sin conocer la anterior.
 * Ambas quedan en la auditoria sin rastro de la contrasena ni de su hash.
 */
@Service
public class ServicioUsuario {

    /** Indice unico del identificador de acceso, creado por {@code V1__esquema_inicial.sql}. */
    private static final String INDICE_IDENTIFICADOR = "uq_usuario_identificador_acceso";

    private static final Sort ORDEN = Sort.by(Sort.Direction.ASC, "identificadorAcceso");

    static final String RECURSO_USUARIO = "USUARIO";
    static final String ACCION_CONTRASENA_CAMBIADA = "CONTRASENA_CAMBIADA";
    static final String ACCION_CONTRASENA_RESTABLECIDA = "CONTRASENA_RESTABLECIDA";
    static final String ACCION_ACCESO_DESBLOQUEADO = "ACCESO_DESBLOQUEADO";

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final SedeRepository sedes;
    private final UsuarioMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final ServicioAuditoria auditoria;
    private final ContextoSeguridad contexto;
    private final BloqueosDeAcceso bloqueos;

    public ServicioUsuario(
            UsuarioRepository usuarios,
            RolRepository roles,
            SedeRepository sedes,
            UsuarioMapper mapper,
            PasswordEncoder passwordEncoder,
            ServicioAuditoria auditoria,
            ContextoSeguridad contexto,
            BloqueosDeAcceso bloqueos) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.sedes = sedes;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.auditoria = auditoria;
        this.contexto = contexto;
        this.bloqueos = bloqueos;
    }

    /**
     * Crea la cuenta con la contrasena que fija el Administrador (ADR-058: no
     * hay infraestructura de correo/SMS para una temporal). Nace activa.
     */
    @Transactional
    public UsuarioDetalle crear(SolicitudCrearUsuario solicitud) {
        Usuario usuario = new Usuario(
                solicitud.identificadorAcceso(), passwordEncoder.encode(solicitud.contrasena()), true);
        usuario.setNombres(solicitud.nombres());
        usuario.setApellidos(solicitud.apellidos());
        List<Long> idsSedes = sedesPermitidas(Set.of(), solicitud.idsSedes());
        // Una cuenta que crea el Jefe de area es de su sede: sin ella no la veria despues.
        UsuarioAutenticado quien = contexto.exigirUsuarioActual();
        if (!quien.esAdministrador() && idsSedes.isEmpty()) {
            throw new AccesoSedeDenegadoException(quien.idsSedes().stream().findFirst().orElse(null));
        }
        aplicarRolesYSedes(usuario, solicitud.idsRoles(), idsSedes);
        return mapper.aDetalle(guardar(usuario));
    }

    /** Listado completo de cuentas (CU-02): no pagina, el numero de usuarios del sistema es acotado. */
    @Transactional(readOnly = true)
    public List<UsuarioResumen> buscar() {
        UsuarioAutenticado quien = contexto.exigirUsuarioActual();
        return usuarios.findAll(ORDEN).stream()
                .filter(usuario -> esVisiblePara(usuario, quien))
                .map(mapper::aResumen)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDetalle consultar(Long id) {
        Usuario usuario = obtenerObligatorio(id);
        if (!esVisiblePara(usuario, contexto.exigirUsuarioActual())) {
            throw new AccessDeniedException("La cuenta no es de su sede.");
        }
        return mapper.aDetalle(usuario);
    }

    /** Nombre, roles y sedes. El identificador de acceso, la contrasena y el estado activo no se tocan aqui. */
    @Transactional
    public UsuarioDetalle editar(Long id, SolicitudEditarUsuario solicitud) {
        Usuario usuario = obtenerGestionable(id);
        List<Long> idsSedes = sedesPermitidas(idsDe(usuario.getSedes()), solicitud.idsSedes());
        exigirRolesSinCambioSiEsCompartida(usuario, solicitud.idsRoles());
        usuario.setNombres(solicitud.nombres());
        usuario.setApellidos(solicitud.apellidos());
        aplicarRolesYSedes(usuario, solicitud.idsRoles(), idsSedes);
        return mapper.aDetalle(usuario);
    }

    /** No existe eliminacion de usuarios: solo se desactivan, para conservar la auditoria de lo que hicieron. */
    @Transactional
    public UsuarioDetalle activar(Long id) {
        Usuario usuario = obtenerSoloDeSusSedes(id);
        usuario.setActivo(true);
        return mapper.aDetalle(usuario);
    }

    /**
     * Devuelve los cinco intentos de inicio de sesion a una cuenta bloqueada
     * por fallos seguidos (decision del 2026-12-12), sin esperar los 15 minutos.
     */
    @Transactional
    public UsuarioDetalle desbloquear(Long id) {
        Usuario usuario = obtenerSoloDeSusSedes(id);
        bloqueos.desbloquear(usuario.getIdentificadorAcceso());
        auditoria.registrar(
                ACCION_ACCESO_DESBLOQUEADO,
                RECURSO_USUARIO,
                usuario.getId(),
                "Acceso de " + usuario.getIdentificadorAcceso() + " desbloqueado tras intentos fallidos.");
        return mapper.aDetalle(usuario);
    }

    @Transactional
    public UsuarioDetalle desactivar(Long id) {
        Usuario usuario = obtenerSoloDeSusSedes(id);
        usuario.setActivo(false);
        return mapper.aDetalle(usuario);
    }

    /**
     * Cambio de la propia contrasena (ADR-113). Se exige la actual para que
     * una sesion abierta en un equipo compartido no baste para apropiarse de
     * la cuenta. El identificador viene de la sesion, nunca del cuerpo.
     */
    @Transactional
    public void cambiarContrasenaPropia(String identificadorAcceso, SolicitudCambiarContrasena solicitud) {
        Usuario usuario = usuarios.findConAutorizacionByIdentificadorAcceso(identificadorAcceso)
                .orElseThrow(() -> new IllegalStateException(
                        "El usuario autenticado " + identificadorAcceso + " no existe."));
        if (!passwordEncoder.matches(solicitud.contrasenaActual(), usuario.getContrasenaHash())) {
            throw new ContrasenaActualIncorrectaException();
        }
        if (passwordEncoder.matches(solicitud.contrasenaNueva(), usuario.getContrasenaHash())) {
            throw new ContrasenaSinCambioException();
        }
        usuario.setContrasenaHash(passwordEncoder.encode(solicitud.contrasenaNueva()));
        auditoria.registrar(
                ACCION_CONTRASENA_CAMBIADA,
                RECURSO_USUARIO,
                usuario.getId(),
                "Contraseña cambiada por el propio usuario " + usuario.getIdentificadorAcceso() + ".");
    }

    /**
     * Restablecimiento por el Administrador (ADR-113): quien olvido su
     * contrasena no puede dar la anterior, asi que no se pide. El detalle de
     * auditoria nombra la cuenta afectada; la contrasena nunca se registra.
     */
    @Transactional
    public void restablecerContrasena(Long id, SolicitudRestablecerContrasena solicitud) {
        // Con la contrasena se entra a todas las sedes de la cuenta: el Jefe de area solo si todas son suyas.
        Usuario usuario = obtenerSoloDeSusSedes(id);
        usuario.setContrasenaHash(passwordEncoder.encode(solicitud.contrasenaNueva()));
        String quien = contexto.exigirUsuarioActual().esAdministrador() ? "el Administrador" : "el Jefe de área";
        auditoria.registrar(
                ACCION_CONTRASENA_RESTABLECIDA,
                RECURSO_USUARIO,
                usuario.getId(),
                "Contraseña de " + usuario.getIdentificadorAcceso() + " restablecida por " + quien + ".");
    }

    private Usuario obtenerObligatorio(Long id) {
        return usuarios.findConRolesYSedesById(id).orElseThrow(() -> new UsuarioNoEncontradoException(id));
    }

    private void aplicarRolesYSedes(Usuario usuario, List<Long> idsRoles, List<Long> idsSedes) {
        boolean jefeDeArea = contexto.exigirUsuarioActual().esJefeDeArea()
                && !contexto.exigirUsuarioActual().esAdministrador();
        usuario.getRoles().clear();
        for (Long idRol : idsRoles) {
            var rol = roles.findById(idRol).orElseThrow(() -> new RolNoEncontradoException(idRol));
            if (jefeDeArea && esDeAdministracion(rol.getNombre())) {
                throw new AccessDeniedException("El Jefe de área no asigna el rol " + rol.getNombre() + ".");
            }
            usuario.getRoles().add(rol);
        }
        usuario.getSedes().clear();
        for (Long idSede : idsSedes) {
            usuario.getSedes().add(sedes.findById(idSede).orElseThrow(() -> new SedeNoEncontradaException(idSede)));
        }
        boolean tieneRolJefe = usuario.getRoles().stream()
                .anyMatch(rol -> RolSistema.JEFE_AREA.nombre().equals(rol.getNombre()));
        if (tieneRolJefe && usuario.getSedes().size() != 1) {
            throw new JefeDeAreaSinSedeUnicaException();
        }
    }

    // --- Alcance del Jefe de area (ADR-123) ---------------------------------

    /**
     * Cuenta que puede gestionar quien opera: cualquiera para el Administrador;
     * para el Jefe de area, una de su sede que no sea de administracion.
     * Tambien la usa {@code ServicioEspecialista}.
     */
    @Transactional(readOnly = true)
    public Usuario obtenerGestionable(Long id) {
        Usuario usuario = obtenerObligatorio(id);
        UsuarioAutenticado quien = contexto.exigirUsuarioActual();
        if (quien.esAdministrador()) {
            return usuario;
        }
        if (!esVisiblePara(usuario, quien) || tieneRolDeAdministracion(usuario)) {
            throw new AccessDeniedException("La cuenta no es de su sede o es de administración.");
        }
        return usuario;
    }

    /** Si quien opera puede ver la cuenta: el Administrador todas; el Jefe de area, las de su sede salvo la del Administrador. */
    public boolean esVisiblePara(Usuario usuario, UsuarioAutenticado quien) {
        if (quien.esAdministrador()) {
            return true;
        }
        boolean esAdministrador = usuario.getRoles().stream()
                .anyMatch(rol -> RolSistema.ADMINISTRADOR.nombre().equals(rol.getNombre()));
        return !esAdministrador && usuario.getSedes().stream().anyMatch(sede -> quien.idsSedes().contains(sede.getId()));
    }

    /**
     * Sedes que quedan tras lo pedido: el Administrador elige libremente; el
     * Jefe de area solo pone o quita las suyas, y las demas de la cuenta se
     * conservan tal cual. Pedir que cambie una ajena es acceso denegado.
     */
    public List<Long> sedesPermitidas(Set<Long> actuales, List<Long> pedidas) {
        UsuarioAutenticado quien = contexto.exigirUsuarioActual();
        if (quien.esAdministrador()) {
            return pedidas;
        }
        Set<Long> suyas = quien.idsSedes();
        Set<Long> ajenasPedidas = pedidas.stream().filter(id -> !suyas.contains(id)).collect(Collectors.toSet());
        Set<Long> ajenasActuales = actuales.stream().filter(id -> !suyas.contains(id)).collect(Collectors.toSet());
        if (!ajenasPedidas.equals(ajenasActuales)) {
            // La primera sede ajena que se intento poner o quitar.
            Long ajena = Stream.concat(ajenasPedidas.stream(), ajenasActuales.stream())
                    .filter(id -> ajenasPedidas.contains(id) != ajenasActuales.contains(id))
                    .findFirst()
                    .orElseThrow();
            throw new AccesoSedeDenegadoException(ajena);
        }
        return pedidas;
    }

    /** Desactivar o activar afecta a todas las sedes de la cuenta: el Jefe de area solo si todas son suyas. */
    private Usuario obtenerSoloDeSusSedes(Long id) {
        Usuario usuario = obtenerGestionable(id);
        UsuarioAutenticado quien = contexto.exigirUsuarioActual();
        if (!quien.esAdministrador()) {
            for (Long idSede : idsDe(usuario.getSedes())) {
                if (!quien.idsSedes().contains(idSede)) {
                    throw new AccesoSedeDenegadoException(idSede);
                }
            }
        }
        return usuario;
    }

    /** Los roles valen en todas las sedes de la cuenta: en una compartida, el Jefe de area no los cambia. */
    private void exigirRolesSinCambioSiEsCompartida(Usuario usuario, List<Long> idsRoles) {
        UsuarioAutenticado quien = contexto.exigirUsuarioActual();
        if (quien.esAdministrador()) {
            return;
        }
        boolean compartida = usuario.getSedes().stream().anyMatch(sede -> !quien.idsSedes().contains(sede.getId()));
        Set<Long> actuales = usuario.getRoles().stream().map(rol -> rol.getId()).collect(Collectors.toSet());
        if (compartida && !actuales.equals(Set.copyOf(idsRoles))) {
            throw new AccessDeniedException("Los roles de una cuenta que trabaja en otras sedes los cambia el Administrador.");
        }
    }

    private static boolean tieneRolDeAdministracion(Usuario usuario) {
        return usuario.getRoles().stream().anyMatch(rol -> esDeAdministracion(rol.getNombre()));
    }

    private static boolean esDeAdministracion(String nombreRol) {
        return RolSistema.ADMINISTRADOR.nombre().equals(nombreRol) || RolSistema.JEFE_AREA.nombre().equals(nombreRol);
    }

    private static Set<Long> idsDe(Set<Sede> sedes) {
        return sedes.stream().map(Sede::getId).collect(Collectors.toSet());
    }

    /**
     * Escribe vaciando la sesion, de modo que el indice unico del
     * identificador de acceso se evalue aqui y no al cerrar la transaccion
     * (mismo patron que {@code ServicioPaciente.guardar} con el DNI, ADR-073).
     */
    private Usuario guardar(Usuario usuario) {
        try {
            return usuarios.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            if (chocaConElIndiceDelIdentificador(e)) {
                throw new IdentificadorAccesoDuplicadoException(usuario.getIdentificadorAcceso());
            }
            throw e;
        }
    }

    private static boolean chocaConElIndiceDelIdentificador(DataIntegrityViolationException e) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(INDICE_IDENTIFICADOR)) {
                return true;
            }
            if (causa.getCause() == causa) {
                return false;
            }
        }
        return false;
    }
}
