package com.caminando.sede.repository;

import com.caminando.sede.domain.Sede;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SedeRepository extends JpaRepository<Sede, Long> {

    /** El codigo identifica a la sede en el negocio y en el codigo de paciente (RB-14). */
    Optional<Sede> findByCodigo(String codigo);

    /** Sedes que comparten pacientes, en orden de codigo (ADR-127). */
    List<Sede> findByGrupoPacientes_IdOrderByCodigoAsc(Long idGrupo);

    /**
     * Carga la sede bloqueando su fila hasta el final de la transaccion.
     *
     * <p>Es la pieza que serializa la generacion del codigo de paciente: dos
     * altas simultaneas en la misma sede no pueden leer el mismo correlativo,
     * porque la segunda espera a que la primera confirme (ADR-050, ADR-065).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sede s where s.id = :id")
    Optional<Sede> bloquearParaCorrelativo(@Param("id") Long id);
}
