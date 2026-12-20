package com.caminando.historiaclinica.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.Objects;

/** Una alteracion observada en un pie concreto, dentro de la evaluacion podologica. */
@Embeddable
public class AlteracionEnPie {

    @Enumerated(EnumType.STRING)
    @Column(name = "pie", nullable = false)
    private Pie pie;

    @Enumerated(EnumType.STRING)
    @Column(name = "alteracion", nullable = false)
    private AlteracionPie alteracion;

    protected AlteracionEnPie() {
        // Requerido por JPA.
    }

    public AlteracionEnPie(Pie pie, AlteracionPie alteracion) {
        this.pie = pie;
        this.alteracion = alteracion;
    }

    public Pie getPie() {
        return pie;
    }

    public AlteracionPie getAlteracion() {
        return alteracion;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof AlteracionEnPie otra)) {
            return false;
        }
        return pie == otra.pie && alteracion == otra.alteracion;
    }

    @Override
    public int hashCode() {
        return Objects.hash(pie, alteracion);
    }
}
