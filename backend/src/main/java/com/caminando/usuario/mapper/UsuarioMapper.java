package com.caminando.usuario.mapper;

import com.caminando.security.BloqueosDeAcceso;
import com.caminando.sede.web.SedeResumen;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.web.RolResumen;
import com.caminando.usuario.web.UsuarioDetalle;
import com.caminando.usuario.web.UsuarioResumen;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Usuario y los objetos de la API (CU-02). */
@Component
public class UsuarioMapper {

    private final BloqueosDeAcceso bloqueos;

    public UsuarioMapper(BloqueosDeAcceso bloqueos) {
        this.bloqueos = bloqueos;
    }

    public UsuarioResumen aResumen(Usuario usuario) {
        return new UsuarioResumen(
                usuario.getId(),
                usuario.getIdentificadorAcceso(),
                usuario.getNombreParaMostrar(),
                usuario.isActivo(),
                roles(usuario),
                sedes(usuario));
    }

    public UsuarioDetalle aDetalle(Usuario usuario) {
        return new UsuarioDetalle(
                usuario.getId(),
                usuario.getIdentificadorAcceso(),
                usuario.getNombres(),
                usuario.getApellidos(),
                usuario.isActivo(),
                roles(usuario),
                sedes(usuario),
                bloqueos.bloqueadoHasta(usuario.getIdentificadorAcceso()).orElse(null));
    }

    /** Orden alfabetico para que la respuesta no dependa del orden de insercion del Set. */
    private static List<RolResumen> roles(Usuario usuario) {
        return usuario.getRoles().stream()
                .map(RolResumen::desde)
                .sorted(Comparator.comparing(RolResumen::nombre))
                .toList();
    }

    private static List<SedeResumen> sedes(Usuario usuario) {
        return usuario.getSedes().stream()
                .map(SedeResumen::desde)
                .sorted(Comparator.comparing(SedeResumen::nombre))
                .toList();
    }
}
