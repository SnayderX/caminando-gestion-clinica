package com.caminando.usuario.service;

import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.web.RolResumen;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta de roles.
 *
 * <p>Solo lectura: los roles iniciales llegan por migracion y son fijos en
 * Fase 1 (ADR-049); no hay alta ni baja. Existe para que la pantalla de
 * usuarios pueda ofrecerlos al asignarlos a una cuenta (CU-02).
 */
@Service
public class ServicioRol {

    private final RolRepository roles;

    public ServicioRol(RolRepository roles) {
        this.roles = roles;
    }

    @Transactional(readOnly = true)
    public List<RolResumen> listar() {
        return roles.findAll(Sort.by(Sort.Direction.ASC, "nombre")).stream()
                .map(RolResumen::desde)
                .toList();
    }
}
