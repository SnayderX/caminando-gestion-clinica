package com.caminando.paquete.domain;

import com.caminando.procedimiento.domain.Procedimiento;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Un procedimiento del paquete con sus sesiones (decision del 2026-12-10):
 * un paquete puede traer, p. ej., 4 de Laser y 2 de Curacion. Vive en el
 * catalogo ({@code paquete_procedimiento}) y congelado en el paquete del
 * paciente ({@code paquete_paciente_procedimiento}).
 */
@Embeddable
public class ProcedimientoDelPaquete {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procedimiento_id", nullable = false)
    private Procedimiento procedimiento;

    @Column(name = "sesiones", nullable = false)
    private int sesiones;

    protected ProcedimientoDelPaquete() {
        // Requerido por JPA.
    }

    public ProcedimientoDelPaquete(Procedimiento procedimiento, int sesiones) {
        this.procedimiento = procedimiento;
        this.sesiones = sesiones;
    }

    public Procedimiento getProcedimiento() {
        return procedimiento;
    }

    public int getSesiones() {
        return sesiones;
    }

    /** «4 de Láser». */
    public String descripcion() {
        return sesiones + " de " + procedimiento.getNombre();
    }
}
