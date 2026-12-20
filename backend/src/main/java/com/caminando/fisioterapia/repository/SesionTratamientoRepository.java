package com.caminando.fisioterapia.repository;

import com.caminando.fisioterapia.domain.SesionTratamiento;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SesionTratamientoRepository extends JpaRepository<SesionTratamiento, Long> {

    /** Sesiones ya registradas en el plan; la siguiente es esta cifra mas uno. */
    long countByPlan_Id(Long idPlan);

    /** Las sesiones de un plan con su cita y especialista, para la lista y la curva de dolor. */
    @EntityGraph(attributePaths = {"atencion", "atencion.cita", "atencion.cita.especialista", "atencion.cita.especialista.usuario"})
    List<SesionTratamiento> findByPlan_IdInOrderByPlan_IdAscNumeroAsc(List<Long> idsPlanes);
}
