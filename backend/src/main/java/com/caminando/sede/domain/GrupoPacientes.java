package com.caminando.sede.domain;

import com.caminando.common.domain.EntidadAuditable;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Conjunto de sedes que comparten pacientes (ADR-127): un usuario ve a los
 * pacientes registrados en las sedes de los grupos de sus sedes, y a ningun
 * otro. America y Kids forman uno; Larco, otro.
 *
 * <p>No tiene nombre ni pantalla propia: se identifica por sus sedes. Nace con
 * la primera sede que lo usa y una sede no cambia de grupo nunca.
 */
@Entity
@Table(name = "grupo_pacientes")
public class GrupoPacientes extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public GrupoPacientes() {
        // Un grupo nuevo no lleva datos: lo definen las sedes que lo comparten.
    }

    public Long getId() {
        return id;
    }
}
