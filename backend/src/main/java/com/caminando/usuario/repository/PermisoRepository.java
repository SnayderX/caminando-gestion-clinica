package com.caminando.usuario.repository;

import com.caminando.usuario.domain.Permiso;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermisoRepository extends JpaRepository<Permiso, Long> {}
