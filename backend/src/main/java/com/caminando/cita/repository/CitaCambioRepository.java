package com.caminando.cita.repository;

import com.caminando.cita.domain.CitaCambio;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CitaCambioRepository extends JpaRepository<CitaCambio, Long> {

    /** Historial de una cita, el mas reciente primero. */
    @EntityGraph(attributePaths = {
        "especialistaAnterior.usuario", "especialistaNuevo.usuario", "realizadoPor"
    })
    List<CitaCambio> findByCita_IdOrderByRealizadoEnDescIdDesc(Long idCita);
}
