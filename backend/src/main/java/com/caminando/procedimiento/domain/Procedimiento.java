package com.caminando.procedimiento.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.inventario.domain.InsumoCantidad;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Procedimiento del catalogo clinico (Fase 2, RF-23; ADR-097). Pertenece a una
 * especialidad (RB-27); la atencion solo ofrece los de la especialidad del
 * especialista de la cita. Lo gestiona el Administrador en pantalla y no se
 * elimina: se desactiva, porque las atenciones pasadas lo referencian.
 *
 * <p>La duracion sugerida se propone al elegirlo en la cita (RB-24, siempre
 * modificable); el precio de referencia es en soles, unico para todas las
 * sedes (RB-31), y lo usara Pagos. Los insumos que consume llegan con
 * Inventario (RB-28).
 */
@Entity
@Table(name = "procedimiento")
public class Procedimiento extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    /**
     * Especialidades que lo hacen (reunion del 2026-09-04, cambia RB-27): al
     * menos una. Laser, ozono o curaciones son de podologos y de tecnicas en
     * enfermeria a la vez, con un solo precio.
     */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "procedimiento_especialidad",
            joinColumns = @JoinColumn(name = "procedimiento_id"),
            inverseJoinColumns = @JoinColumn(name = "especialidad_id"))
    private Set<Especialidad> especialidades = new LinkedHashSet<>();

    @Column(name = "duracion_sugerida_minutos")
    private Integer duracionSugeridaMinutos;

    @Column(name = "precio_referencia")
    private BigDecimal precioReferencia;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    /** Insumos y cantidades que consume (RB-28); la atencion los propone y el especialista ajusta. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "procedimiento_insumo", joinColumns = @JoinColumn(name = "procedimiento_id"))
    private List<InsumoCantidad> insumos = new ArrayList<>();

    protected Procedimiento() {
        // Requerido por JPA.
    }

    public Procedimiento(String nombre, Especialidad especialidad) {
        this(nombre, List.of(especialidad));
    }

    public Procedimiento(String nombre, Collection<Especialidad> especialidades) {
        this.nombre = nombre;
        this.especialidades.addAll(especialidades);
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Set<Especialidad> getEspecialidades() {
        return especialidades;
    }

    /** Si alguna de sus especialidades esta entre las indicadas (RB-27, reunion del 2026-09-04). */
    public boolean esDeAlgunaDe(Set<Long> idsEspecialidades) {
        return especialidades.stream().map(Especialidad::getId).anyMatch(idsEspecialidades::contains);
    }

    /** Reemplaza el conjunto entero de especialidades; nunca queda vacio (lo exige la solicitud). */
    public void reemplazarEspecialidades(Collection<Especialidad> nuevas) {
        this.especialidades.clear();
        this.especialidades.addAll(nuevas);
    }

    public Integer getDuracionSugeridaMinutos() {
        return duracionSugeridaMinutos;
    }

    public void setDuracionSugeridaMinutos(Integer duracionSugeridaMinutos) {
        this.duracionSugeridaMinutos = duracionSugeridaMinutos;
    }

    public BigDecimal getPrecioReferencia() {
        return precioReferencia;
    }

    public void setPrecioReferencia(BigDecimal precioReferencia) {
        this.precioReferencia = precioReferencia;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public List<InsumoCantidad> getInsumos() {
        return insumos;
    }
}
