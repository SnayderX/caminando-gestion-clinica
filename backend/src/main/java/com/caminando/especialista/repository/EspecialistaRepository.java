package com.caminando.especialista.repository;

import com.caminando.especialista.domain.Especialista;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EspecialistaRepository extends JpaRepository<Especialista, Long> {

    /** Carga tambien sus sedes y especialidades, necesarias para validar la Cita (RB-05, ADR-040). */
    @EntityGraph(attributePaths = {"usuario", "sedes", "especialidades"})
    Optional<Especialista> findConDetalleById(Long id);

    /**
     * Especialista vinculado a la cuenta de acceso indicada (ADR-039, ADR-061),
     * para que consulte sus propias citas mediante su usuario (RB-25).
     */
    Optional<Especialista> findByUsuario_Id(Long idUsuario);

    /**
     * Listado para elegir especialista al crear una cita, filtrado por sede
     * cuando se indica (RB-05), y para la gestion del Administrador (CU-04).
     * Ordenado por apellido y nombre para que la pantalla no dependa del orden
     * de insercion.
     */
    @EntityGraph(attributePaths = {"usuario", "sedes", "especialidades"})
    @Query("""
            select e from Especialista e
            where :idSede is null or :idSede in (select s.id from e.sedes s)
            order by e.usuario.apellidos, e.usuario.nombres, e.usuario.identificadorAcceso
            """)
    List<Especialista> buscar(@Param("idSede") Long idSede);
}
