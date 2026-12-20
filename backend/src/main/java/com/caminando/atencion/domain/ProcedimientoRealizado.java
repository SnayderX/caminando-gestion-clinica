package com.caminando.atencion.domain;

import com.caminando.paquete.domain.PaquetePaciente;
import com.caminando.procedimiento.domain.Procedimiento;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;

/**
 * Un procedimiento realizado en la atencion ({@code atencion_procedimiento})
 * con su precio congelado en ese momento (ADR-103): el importe de la cita no
 * cambia cuando cambia el precio de referencia del catalogo.
 *
 * <p>Si consumio una sesion de un paquete del paciente (ADR-125), lo apunta y
 * no suma al importe de la cita: se paga con las cuotas del paquete.
 */
@Embeddable
public class ProcedimientoRealizado {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procedimiento_id", nullable = false)
    private Procedimiento procedimiento;

    @Column(name = "precio", nullable = false)
    private BigDecimal precio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paquete_paciente_id")
    private PaquetePaciente paquete;

    protected ProcedimientoRealizado() {
        // Requerido por JPA.
    }

    public ProcedimientoRealizado(Procedimiento procedimiento, BigDecimal precio) {
        this.procedimiento = procedimiento;
        this.precio = precio;
    }

    public Procedimiento getProcedimiento() {
        return procedimiento;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public PaquetePaciente getPaquete() {
        return paquete;
    }

    public void setPaquete(PaquetePaciente paquete) {
        this.paquete = paquete;
    }

    /** Lo que suma al importe de la cita: su precio, o nada si lo cubre un paquete. */
    public BigDecimal importe() {
        return paquete == null ? precio : BigDecimal.ZERO;
    }
}
