package com.caminando.historiaclinica.repository;

import com.caminando.historiaclinica.domain.TipoAlergia;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TipoAlergiaRepository extends JpaRepository<TipoAlergia, Long> {

    List<TipoAlergia> findAllByOrderByOrden();

    Optional<TipoAlergia> findByCodigo(String codigo);
}
