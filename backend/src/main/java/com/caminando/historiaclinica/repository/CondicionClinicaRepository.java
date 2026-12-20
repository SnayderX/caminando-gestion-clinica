package com.caminando.historiaclinica.repository;

import com.caminando.historiaclinica.domain.CondicionClinica;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CondicionClinicaRepository extends JpaRepository<CondicionClinica, Long> {

    List<CondicionClinica> findAllByOrderByOrden();

    Optional<CondicionClinica> findByCodigo(String codigo);
}
