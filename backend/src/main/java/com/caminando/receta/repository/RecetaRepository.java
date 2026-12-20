package com.caminando.receta.repository;

import com.caminando.receta.domain.Receta;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecetaRepository extends JpaRepository<Receta, Long> {

    /** Recetas de una atencion, mas reciente primero, con todo lo que la pantalla muestra. */
    @EntityGraph(attributePaths = {"especialista", "especialista.usuario", "emitidaPor", "documento", "lineas"})
    List<Receta> findByAtencion_IdOrderByEmitidaEnDescIdDesc(Long idAtencion);
}
