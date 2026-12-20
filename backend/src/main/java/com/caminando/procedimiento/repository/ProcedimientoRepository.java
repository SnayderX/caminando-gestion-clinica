package com.caminando.procedimiento.repository;

import com.caminando.procedimiento.domain.Procedimiento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcedimientoRepository extends JpaRepository<Procedimiento, Long> {

    @EntityGraph(attributePaths = {"especialidades", "insumos", "insumos.producto"})
    Optional<Procedimiento> findConEspecialidadById(Long id);

    /**
     * Catalogo, filtrado por especialidad cuando se indica (RB-27). Los
     * inactivos solo salen si se piden: la atencion no los ofrece, la gestion
     * del Administrador si los lista.
     */
    @EntityGraph(attributePaths = {"especialidades", "insumos", "insumos.producto"})
    @Query("""
            select distinct p from Procedimiento p
            where (:idEspecialidad is null
                   or exists (select 1 from p.especialidades e where e.id = :idEspecialidad))
              and (:incluirInactivos = true or p.activo = true)
            order by p.nombre
            """)
    List<Procedimiento> buscar(
            @Param("idEspecialidad") Long idEspecialidad, @Param("incluirInactivos") boolean incluirInactivos);
}
