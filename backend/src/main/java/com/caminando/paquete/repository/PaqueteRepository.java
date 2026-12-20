package com.caminando.paquete.repository;

import com.caminando.paquete.domain.Paquete;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PaqueteRepository extends JpaRepository<Paquete, Long> {

    /** Catalogo completo por nombre, activos e inactivos (ADR-125). */
    @Query("select p from Paquete p order by lower(p.nombre)")
    List<Paquete> listarPorNombre();

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}
