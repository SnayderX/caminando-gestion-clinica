package com.caminando.paquete.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.paciente.domain.Paciente;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

/**
 * Paquete asignado a un paciente (reunion del 2026-10-08, ADR-125). Vendido
 * en una sede, que es la que cobra sus cuotas; sus sesiones se usan en
 * cualquiera. Congela nombre, procedimientos con sus sesiones y precio del
 * catalogo al asignarse. Las sesiones usadas no se guardan: se cuentan de los
 * procedimientos realizados que lo apuntan.
 */
@Entity
@Table(name = "paquete_paciente")
public class PaquetePaciente extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false, updatable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paquete_id", nullable = false, updatable = false)
    private Paquete paquete;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    @Column(name = "nombre", nullable = false, updatable = false)
    private String nombre;

    @ElementCollection
    @CollectionTable(name = "paquete_paciente_procedimiento", joinColumns = @JoinColumn(name = "paquete_paciente_id"))
    @OrderColumn(name = "orden")
    @BatchSize(size = 100)
    private List<ProcedimientoDelPaquete> procedimientos = new ArrayList<>();

    @Column(name = "sesiones", nullable = false, updatable = false)
    private int sesiones;

    @Column(name = "precio", nullable = false, updatable = false)
    private BigDecimal precio;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    private EstadoPaquete estado = EstadoPaquete.ACTIVO;

    @Column(name = "motivo_abandono")
    private String motivoAbandono;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asignado_por_id", nullable = false, updatable = false)
    private Usuario asignadoPor;

    @Column(name = "asignado_en", nullable = false, updatable = false)
    private Instant asignadoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "abandonado_por_id")
    private Usuario abandonadoPor;

    @Column(name = "abandonado_en")
    private Instant abandonadoEn;

    @OneToMany(mappedBy = "paquete", cascade = CascadeType.ALL)
    @OrderBy("numero")
    private List<CuotaPaquete> cuotas = new ArrayList<>();

    protected PaquetePaciente() {
        // Requerido por JPA.
    }

    /**
     * Asigna el paquete del catalogo con los vencimientos dados, uno por
     * cuota. Las cuotas son iguales: el precio entre el numero de cuotas,
     * truncado al centimo, y la ultima absorbe el resto.
     */
    public PaquetePaciente(
            Paciente paciente, Paquete paquete, Sede sede, List<LocalDate> vencimientos, Usuario asignadoPor, Instant asignadoEn) {
        this.paciente = paciente;
        this.paquete = paquete;
        this.sede = sede;
        this.nombre = paquete.getNombre();
        paquete.getProcedimientos().forEach(
                uno -> procedimientos.add(new ProcedimientoDelPaquete(uno.getProcedimiento(), uno.getSesiones())));
        this.sesiones = paquete.getSesiones();
        this.precio = paquete.getPrecio();
        this.asignadoPor = asignadoPor;
        this.asignadoEn = asignadoEn;

        int numero = vencimientos.size();
        BigDecimal cuota = precio.divide(BigDecimal.valueOf(numero), 2, RoundingMode.DOWN);
        BigDecimal ultima = precio.subtract(cuota.multiply(BigDecimal.valueOf(numero - 1L)));
        for (int i = 0; i < numero; i++) {
            cuotas.add(new CuotaPaquete(this, i + 1, i == numero - 1 ? ultima : cuota, vencimientos.get(i)));
        }
    }

    public void abandonar(String motivo, Usuario quien, Instant cuando) {
        this.estado = EstadoPaquete.ABANDONADO;
        this.motivoAbandono = motivo;
        this.abandonadoPor = quien;
        this.abandonadoEn = cuando;
    }

    /** Completado si gasto sus sesiones, Activo si no; un abandonado se queda como esta. */
    public void recalcularEstado(long sesionesUsadas) {
        if (estado == EstadoPaquete.ABANDONADO) {
            return;
        }
        estado = sesionesUsadas >= sesiones ? EstadoPaquete.COMPLETADO : EstadoPaquete.ACTIVO;
    }

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public Paquete getPaquete() {
        return paquete;
    }

    public Sede getSede() {
        return sede;
    }

    public String getNombre() {
        return nombre;
    }

    public List<ProcedimientoDelPaquete> getProcedimientos() {
        return procedimientos;
    }

    /** Sesiones que trae para ese procedimiento; cero si no lo incluye. */
    public int sesionesDe(Long idProcedimiento) {
        return procedimientos.stream()
                .filter(uno -> uno.getProcedimiento().getId().equals(idProcedimiento))
                .mapToInt(ProcedimientoDelPaquete::getSesiones)
                .sum();
    }

    /** «4 de Láser + 2 de Curación». */
    public String descripcionProcedimientos() {
        return Paquete.describir(procedimientos);
    }

    public int getSesiones() {
        return sesiones;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public EstadoPaquete getEstado() {
        return estado;
    }

    public String getMotivoAbandono() {
        return motivoAbandono;
    }

    public Usuario getAsignadoPor() {
        return asignadoPor;
    }

    public Instant getAsignadoEn() {
        return asignadoEn;
    }

    public Usuario getAbandonadoPor() {
        return abandonadoPor;
    }

    public Instant getAbandonadoEn() {
        return abandonadoEn;
    }

    public List<CuotaPaquete> getCuotas() {
        return cuotas;
    }
}
