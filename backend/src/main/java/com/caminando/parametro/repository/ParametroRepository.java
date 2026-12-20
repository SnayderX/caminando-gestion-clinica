package com.caminando.parametro.repository;

import com.caminando.parametro.domain.Parametro;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ParametroRepository extends JpaRepository<Parametro, String> {

    /** Todos los parametros con quien los cambio, en una sola consulta: son pocos. */
    @EntityGraph(attributePaths = "actualizadoPor")
    @Query("select p from Parametro p order by p.clave")
    List<Parametro> findAllConActualizadoPor();
}
