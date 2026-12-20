package com.caminando.usuario.repository;

import com.caminando.usuario.domain.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Carga el usuario con sus roles, permisos y sedes ya inicializados; es la
     * consulta que alimenta el contexto de seguridad.
     */
    @EntityGraph(attributePaths = {"roles", "roles.permisos", "sedes"})
    Optional<Usuario> findConAutorizacionByIdentificadorAcceso(String identificadorAcceso);

    @EntityGraph(attributePaths = {"roles", "roles.permisos", "sedes"})
    Optional<Usuario> findConAutorizacionById(Long id);

    /** Listado de cuentas (CU-02): roles y sedes ya inicializados, sin permisos, que aqui no hacen falta. */
    @Override
    @EntityGraph(attributePaths = {"roles", "sedes"})
    List<Usuario> findAll(Sort orden);

    @EntityGraph(attributePaths = {"roles", "sedes"})
    Optional<Usuario> findConRolesYSedesById(Long id);
}
