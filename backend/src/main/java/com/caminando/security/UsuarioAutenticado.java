package com.caminando.security;

import com.caminando.usuario.domain.Usuario;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Usuario autenticado tal como lo ve la capa de seguridad: identidad, roles,
 * permisos y sedes sobre las que puede operar.
 *
 * <p>Es la instantanea que se construye a partir de la entidad {@code Usuario} y
 * que viaja como principal dentro del contexto de seguridad. No expone la
 * contrasena mas alla del hash que Spring Security necesita para comparar
 * durante el login.
 */
public final class UsuarioAutenticado implements UserDetails {

    private final Long id;
    private final String identificadorAcceso;
    /** Nombre para mostrar (ADR-089). Cae al identificador si la cuenta no lo tiene. */
    private final String nombre;
    private final String contrasenaHash;
    private final boolean activo;
    private final List<String> roles;
    private final List<String> permisos;
    private final List<SedeAutorizada> sedes;
    private final Set<Long> idsSedes;
    /** Grupos de pacientes de sus sedes: los pacientes que puede ver (ADR-127). */
    private final Set<Long> idsGruposPacientes;
    private final Set<GrantedAuthority> autoridades;

    public UsuarioAutenticado(
            Long id,
            String identificadorAcceso,
            String nombre,
            String contrasenaHash,
            boolean activo,
            List<String> roles,
            List<String> permisos,
            List<SedeAutorizada> sedes) {
        this(id, identificadorAcceso, nombre, contrasenaHash, activo, roles, permisos, sedes, Set.of());
    }

    public UsuarioAutenticado(
            Long id,
            String identificadorAcceso,
            String nombre,
            String contrasenaHash,
            boolean activo,
            List<String> roles,
            List<String> permisos,
            List<SedeAutorizada> sedes,
            Set<Long> idsGruposPacientes) {
        this.id = id;
        this.identificadorAcceso = identificadorAcceso;
        this.nombre = nombre;
        this.contrasenaHash = contrasenaHash;
        this.activo = activo;
        this.roles = List.copyOf(roles);
        this.permisos = List.copyOf(permisos);
        this.sedes = List.copyOf(sedes);
        this.idsSedes = this.sedes.stream().map(SedeAutorizada::id).collect(Collectors.toUnmodifiableSet());
        this.idsGruposPacientes = Set.copyOf(idsGruposPacientes);

        Set<GrantedAuthority> construidas = new LinkedHashSet<>();
        this.roles.forEach(rol -> construidas.add(new SimpleGrantedAuthority(Autoridades.deRol(rol))));
        this.permisos.forEach(permiso -> construidas.add(new SimpleGrantedAuthority(Autoridades.dePermiso(permiso))));
        this.autoridades = Set.copyOf(construidas);
    }

    /**
     * Construye la instantanea a partir de la entidad. Las colecciones de roles,
     * permisos y sedes deben venir ya inicializadas.
     */
    public static UsuarioAutenticado desde(Usuario usuario) {
        return desde(usuario, Set.of());
    }

    /**
     * {@code gruposComoEspecialista}: los grupos de pacientes de las sedes donde
     * atiende, si tiene perfil de especialista. Esas sedes ({@code
     * especialista_sede}) pueden no estar en las de su cuenta, y tambien
     * deciden que pacientes ve (ADR-127).
     */
    public static UsuarioAutenticado desde(Usuario usuario, Set<Long> gruposComoEspecialista) {
        List<String> roles = usuario.getRoles().stream()
                .map(rol -> rol.getNombre())
                .toList();
        List<String> permisos = usuario.getRoles().stream()
                .flatMap(rol -> rol.getPermisos().stream())
                .map(permiso -> permiso.getCodigo())
                .distinct()
                .toList();
        List<SedeAutorizada> sedes = usuario.getSedes().stream()
                .map(sede -> new SedeAutorizada(sede.getId(), sede.getCodigo(), sede.getNombre(), sede.isActiva()))
                .toList();
        Set<Long> idsGruposPacientes = new LinkedHashSet<>(gruposComoEspecialista);
        usuario.getSedes().forEach(sede -> idsGruposPacientes.add(sede.getGrupoPacientes().getId()));
        return new UsuarioAutenticado(
                usuario.getId(),
                usuario.getIdentificadorAcceso(),
                usuario.getNombreParaMostrar(),
                usuario.getContrasenaHash(),
                usuario.isActivo(),
                roles,
                permisos,
                sedes,
                idsGruposPacientes);
    }

    public Long id() {
        return id;
    }

    public String nombre() {
        return nombre;
    }

    public List<String> roles() {
        return roles;
    }

    public List<String> permisos() {
        return permisos;
    }

    public List<SedeAutorizada> sedes() {
        return sedes;
    }

    /** Identificadores de las sedes sobre las que el usuario puede operar. */
    public Set<Long> idsSedes() {
        return idsSedes;
    }

    /**
     * Grupos de pacientes de las sedes del usuario (ADR-127). Para el
     * Administrador, que no figura en {@code usuario_sede} (ADR-055), viene
     * vacio: ve a todos, y eso lo decide {@code AlcancePacientes}, no este
     * conjunto.
     */
    public Set<Long> idsGruposPacientes() {
        return idsGruposPacientes;
    }

    /** Indica si el usuario tiene el rol Administrador (ADR-049, ADR-056). */
    public boolean esAdministrador() {
        return autoridades.stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(RolSistema.ADMINISTRADOR.autoridad()::equals);
    }

    /** Indica si el usuario tiene el rol Jefe de area: Administrador de su sede (ADR-123). */
    public boolean esJefeDeArea() {
        return autoridades.stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(RolSistema.JEFE_AREA.autoridad()::equals);
    }

    /**
     * Administrador o Jefe de area: quien puede lo que la matriz reserva a la
     * administracion (regularizar un dia pasado, operar con la caja cerrada,
     * ver el stock). El Jefe de area lo hace solo en su sede: el alcance por
     * sede se sigue exigiendo aparte (ADR-123).
     */
    public boolean esAdministracion() {
        return esAdministrador() || esJefeDeArea();
    }

    /**
     * Alcance por sede. El Administrador opera sobre cualquier sede sin estar
     * registrado en {@code usuario_sede} (ADR-055); el resto de roles necesita
     * la sede asignada (RB-04).
     */
    public boolean puedeOperarEnSede(Long idSede) {
        if (idSede == null) {
            return false;
        }
        return esAdministrador() || idsSedes.contains(idSede);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return autoridades;
    }

    @Override
    public String getPassword() {
        return contrasenaHash;
    }

    @Override
    public String getUsername() {
        return identificadorAcceso;
    }

    @Override
    public boolean isEnabled() {
        return activo;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public String toString() {
        // Nunca debe incluir el hash de la contrasena.
        return "UsuarioAutenticado[id=" + id + ", identificadorAcceso=" + identificadorAcceso + "]";
    }
}
