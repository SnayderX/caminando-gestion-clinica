package com.caminando.security;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IntentoAccesoRepository extends JpaRepository<IntentoAcceso, String> {

    /** Crea la fila si no existe, sin fallar si otra peticion la creo a la vez. */
    @Modifying
    @Query(value = "insert into intento_acceso (identificador) values (:identificador) on conflict do nothing",
            nativeQuery = true)
    void asegurar(@Param("identificador") String identificador);

    /**
     * La fila bloqueada hasta el fin de la transaccion: los intentos del mismo
     * identificador van de uno en uno, y lanzar cien a la vez no da cien
     * oportunidades antes del bloqueo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from IntentoAcceso i where i.identificador = :identificador")
    Optional<IntentoAcceso> findParaActualizar(@Param("identificador") String identificador);

    /** Bloqueo vigente de un identificador, para mostrarlo al Administrador. */
    @Query("select i.bloqueadoHasta from IntentoAcceso i where i.identificador = :identificador"
            + " and i.bloqueadoHasta > :ahora")
    Optional<Instant> bloqueoVigente(@Param("identificador") String identificador, @Param("ahora") Instant ahora);

    /** Olvida los fallos que ya no cuentan, para que la tabla no crezca con nombres inventados. */
    @Modifying
    @Query("delete from IntentoAcceso i where i.identificador <> :actual and (i.ultimoFallo is null or i.ultimoFallo < :limite)"
            + " and (i.bloqueadoHasta is null or i.bloqueadoHasta < :ahora)")
    int olvidarCaducados(
            @Param("actual") String actual, @Param("limite") Instant limite, @Param("ahora") Instant ahora);
}
