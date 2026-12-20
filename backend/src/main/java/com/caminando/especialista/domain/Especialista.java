package com.caminando.especialista.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Perfil profesional. Tiene siempre un {@link Usuario}, que es su cuenta de
 * acceso y de donde sale su nombre (ADR-090, que sustituye a ADR-039 y
 * ADR-061: el vinculo era opcional y eso dejaba especialistas que no se podian
 * mostrar ni autenticar). Trabaja en una o varias sedes (RB-05) y puede tener
 * varias especialidades (ADR-040).
 */
@Entity
@Table(name = "especialista")
public class Especialista extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "especialista_sede",
            joinColumns = @JoinColumn(name = "especialista_id"),
            inverseJoinColumns = @JoinColumn(name = "sede_id"))
    private Set<Sede> sedes = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "especialista_especialidad",
            joinColumns = @JoinColumn(name = "especialista_id"),
            inverseJoinColumns = @JoinColumn(name = "especialidad_id"))
    private Set<Especialidad> especialidades = new LinkedHashSet<>();

    protected Especialista() {
        // Requerido por JPA.
    }

    public Especialista(Usuario usuario) {
        this.usuario = usuario;
    }

    /** Nombre profesional: el de su usuario (ADR-089). */
    public String getNombre() {
        return usuario.getNombreParaMostrar();
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public Set<Sede> getSedes() {
        return sedes;
    }

    public Set<Especialidad> getEspecialidades() {
        return especialidades;
    }
}
