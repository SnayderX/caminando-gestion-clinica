package com.caminando.especialista.mapper;

import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.web.EspecialidadResumen;
import com.caminando.especialista.web.EspecialistaDetalle;
import com.caminando.especialista.web.EspecialistaListado;
import com.caminando.sede.web.SedeResumen;
import com.caminando.usuario.domain.Usuario;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Especialista y los objetos de la API. */
@Component
public class EspecialistaMapper {

    public EspecialistaListado aListado(Especialista especialista) {
        return new EspecialistaListado(
                especialista.getId(),
                especialista.getNombre(),
                especialista.getUsuario().getIdentificadorAcceso(),
                especialista.getUsuario().isActivo(),
                sedes(especialista),
                especialidades(especialista).stream().map(EspecialidadResumen::nombre).toList());
    }

    public EspecialistaDetalle aDetalle(Especialista especialista) {
        Usuario usuario = especialista.getUsuario();
        return new EspecialistaDetalle(
                especialista.getId(),
                usuario.getId(),
                usuario.getIdentificadorAcceso(),
                especialista.getNombre(),
                usuario.getNombres(),
                usuario.getApellidos(),
                usuario.isActivo(),
                sedes(especialista),
                especialidades(especialista));
    }

    /** Orden alfabetico para que la respuesta no dependa del orden de insercion del Set. */
    private static List<SedeResumen> sedes(Especialista especialista) {
        return especialista.getSedes().stream()
                .map(SedeResumen::desde)
                .sorted(Comparator.comparing(SedeResumen::nombre))
                .toList();
    }

    private static List<EspecialidadResumen> especialidades(Especialista especialista) {
        return especialista.getEspecialidades().stream()
                .map(EspecialidadResumen::desde)
                .sorted(Comparator.comparing(EspecialidadResumen::nombre))
                .toList();
    }
}
