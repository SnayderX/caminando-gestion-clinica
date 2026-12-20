package com.caminando.sede.domain;

import com.caminando.common.domain.EntidadAuditable;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Clinica en una ubicacion determinada. El modelo admite nuevas sedes (RB-03)
 * y desde ADR-111 el Administrador las gestiona en pantalla: direccion y
 * telefono para los membretes, y un estado activa. Una sede inactiva no recibe
 * citas ni pacientes nuevos, pero conserva todo lo que ya tiene; no se elimina.
 */
@Entity
@Table(name = "sede")
public class Sede extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    /** Codigo de la sede; forma parte del codigo de paciente (RB-14). */
    @Column(name = "codigo", nullable = false, unique = true)
    private String codigo;

    /** Correlativo de pacientes registrados en esta sede (RB-14). */
    @Column(name = "correlativo_paciente", nullable = false)
    private long correlativoPaciente;

    @Column(name = "direccion")
    private String direccion;

    @Column(name = "telefono")
    private String telefono;

    @Column(name = "activa", nullable = false)
    private boolean activa = true;

    /** Con que sedes comparte pacientes (ADR-127). Se fija al crearla y no cambia. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "grupo_pacientes_id", nullable = false, updatable = false)
    private GrupoPacientes grupoPacientes;

    protected Sede() {
        // Requerido por JPA.
    }

    /** Una sede que no comparte pacientes con ninguna otra: nace con su propio grupo. */
    public Sede(String nombre, String codigo) {
        this(nombre, codigo, new GrupoPacientes());
    }

    /** Una sede que comparte pacientes con las del grupo indicado. */
    public Sede(String nombre, String codigo, GrupoPacientes grupoPacientes) {
        this.nombre = nombre;
        this.codigo = codigo;
        this.grupoPacientes = grupoPacientes;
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

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public long getCorrelativoPaciente() {
        return correlativoPaciente;
    }

    public void setCorrelativoPaciente(long correlativoPaciente) {
        this.correlativoPaciente = correlativoPaciente;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }

    public GrupoPacientes getGrupoPacientes() {
        return grupoPacientes;
    }

    /** Si las dos sedes comparten pacientes (ADR-127). */
    public boolean compartePacientesCon(Sede otra) {
        GrupoPacientes suyo = otra.getGrupoPacientes();
        return grupoPacientes == suyo
                || (grupoPacientes.getId() != null && grupoPacientes.getId().equals(suyo.getId()));
    }
}
