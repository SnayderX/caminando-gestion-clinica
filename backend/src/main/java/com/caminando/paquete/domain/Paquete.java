package com.caminando.paquete.domain;

import com.caminando.common.domain.EntidadAuditable;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

/**
 * Paquete del catalogo (reunion del 2026-10-08, ADR-125): sus procedimientos
 * con las sesiones de cada uno (varios desde el 2026-12-10), el precio total
 * en soles y en cuantas cuotas se paga. Lo
 * gestiona el Administrador; no se elimina, se desactiva. Asignarlo a un
 * paciente congela sus valores en {@link PaquetePaciente}.
 */
@Entity
@Table(name = "paquete")
public class Paquete extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @ElementCollection
    @CollectionTable(name = "paquete_procedimiento", joinColumns = @JoinColumn(name = "paquete_id"))
    @OrderColumn(name = "orden")
    @BatchSize(size = 100)
    private List<ProcedimientoDelPaquete> procedimientos = new ArrayList<>();

    /** Total de sesiones: la suma de las de sus procedimientos. */
    @Column(name = "sesiones", nullable = false)
    private int sesiones;

    @Column(name = "precio", nullable = false)
    private BigDecimal precio;

    @Column(name = "numero_cuotas", nullable = false)
    private int numeroCuotas;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    protected Paquete() {
        // Requerido por JPA.
    }

    public Paquete(String nombre, List<ProcedimientoDelPaquete> procedimientos, BigDecimal precio, int numeroCuotas) {
        actualizar(nombre, procedimientos, precio, numeroCuotas);
    }

    public final void actualizar(
            String nombre, List<ProcedimientoDelPaquete> procedimientos, BigDecimal precio, int numeroCuotas) {
        this.nombre = nombre;
        this.procedimientos.clear();
        this.procedimientos.addAll(procedimientos);
        this.sesiones = procedimientos.stream().mapToInt(ProcedimientoDelPaquete::getSesiones).sum();
        this.precio = precio;
        this.numeroCuotas = numeroCuotas;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public List<ProcedimientoDelPaquete> getProcedimientos() {
        return procedimientos;
    }

    /** «4 de Láser + 2 de Curación». */
    public String descripcionProcedimientos() {
        return describir(procedimientos);
    }

    static String describir(List<ProcedimientoDelPaquete> procedimientos) {
        return String.join(" + ", procedimientos.stream().map(ProcedimientoDelPaquete::descripcion).toList());
    }

    public int getSesiones() {
        return sesiones;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public int getNumeroCuotas() {
        return numeroCuotas;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
