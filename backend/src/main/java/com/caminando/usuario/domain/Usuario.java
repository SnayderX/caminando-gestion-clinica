package com.caminando.usuario.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.sede.domain.Sede;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Cuenta de acceso al sistema. Un usuario puede pertenecer a varias sedes
 * (RB-04) y tener varios roles.
 *
 * Lleva el nombre de la persona (ADR-089): es lo que se muestra en pantalla,
 * mientras que el identificador de acceso sirve para autenticarse. Puede
 * faltar en cuentas creadas por bootstrap (ADR-058); en ese caso la interfaz
 * cae al identificador.
 */
@Entity
@Table(name = "usuario")
public class Usuario extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "identificador_acceso", nullable = false, unique = true)
    private String identificadorAcceso;

    /** La contrasena se almacena unicamente como hash. */
    @Column(name = "contrasena_hash", nullable = false)
    private String contrasenaHash;

    @Column(name = "activo", nullable = false)
    private boolean activo;

    @Column(name = "nombres")
    private String nombres;

    @Column(name = "apellidos")
    private String apellidos;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "usuario_rol",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "rol_id"))
    private Set<Rol> roles = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "usuario_sede",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "sede_id"))
    private Set<Sede> sedes = new LinkedHashSet<>();

    protected Usuario() {
        // Requerido por JPA.
    }

    public Usuario(String identificadorAcceso, String contrasenaHash, boolean activo) {
        this.identificadorAcceso = identificadorAcceso;
        this.contrasenaHash = contrasenaHash;
        this.activo = activo;
    }

    public Long getId() {
        return id;
    }

    public String getIdentificadorAcceso() {
        return identificadorAcceso;
    }

    public void setIdentificadorAcceso(String identificadorAcceso) {
        this.identificadorAcceso = identificadorAcceso;
    }

    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public void setContrasenaHash(String contrasenaHash) {
        this.contrasenaHash = contrasenaHash;
    }

    public String getNombres() {
        return nombres;
    }

    public void setNombres(String nombres) {
        this.nombres = nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    /**
     * Como se nombra a esta persona en la interfaz.
     *
     * Cae al identificador de acceso mientras la cuenta no tenga nombre, para
     * que ninguna pantalla se quede sin nada que mostrar.
     */
    public String getNombreParaMostrar() {
        String completo = ((nombres == null ? "" : nombres) + " " + (apellidos == null ? "" : apellidos)).trim();
        return completo.isEmpty() ? identificadorAcceso : completo;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Set<Rol> getRoles() {
        return roles;
    }

    public Set<Sede> getSedes() {
        return sedes;
    }
}
