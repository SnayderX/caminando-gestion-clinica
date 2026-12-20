package com.caminando.paciente.service;

import com.caminando.paciente.domain.Paciente;
import com.caminando.sede.domain.Sede;
import com.caminando.security.ContextoSeguridad;
import com.caminando.security.UsuarioAutenticado;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Que pacientes puede ver el usuario autenticado (ADR-127, deroga la parte de
 * ADR-066 y ADR-077 que no restringia por sede): los registrados en las sedes
 * de los grupos de sus sedes. El Administrador ve a todos (ADR-055).
 *
 * <p>Un paciente que no puede ver no existe para el: se responde como no
 * encontrado, nunca como acceso denegado, para no confirmar que es paciente de
 * otro grupo. Todo modulo que carga un paciente, o algo que lleva uno, pasa
 * por aqui.
 */
@Component
public class AlcancePacientes {

    private final ContextoSeguridad contexto;

    public AlcancePacientes(ContextoSeguridad contexto) {
        this.contexto = contexto;
    }

    /**
     * Grupos cuyos pacientes ve el usuario; vacio si no ve ninguno. {@code
     * Optional.empty()} es «todos», el caso del Administrador: las consultas
     * no filtran.
     */
    public Optional<Set<Long>> gruposVisibles() {
        UsuarioAutenticado usuario = contexto.exigirUsuarioActual();
        return usuario.esAdministrador() ? Optional.empty() : Optional.of(usuario.idsGruposPacientes());
    }

    public boolean puedeVer(Paciente paciente) {
        return gruposVisibles()
                .map(grupos -> grupos.contains(paciente.getGrupoPacientes().getId()))
                .orElse(true);
    }

    /** @throws PacienteNoEncontradoException si es de un grupo que el usuario no ve */
    public Paciente exigirVisible(Paciente paciente) {
        if (!puedeVer(paciente)) {
            throw new PacienteNoEncontradoException(paciente.getId());
        }
        return paciente;
    }

    /**
     * Una cita, una venta o un paquete en {@code sede} solo puede ser de un
     * paciente de su grupo: si no, el paciente apareceria en la agenda o en
     * los listados de una sede que no debe verlo.
     *
     * @throws PacienteDeOtroGrupoException si la sede no comparte pacientes con la del registro
     */
    public void exigirDelGrupoDe(Paciente paciente, Sede sede) {
        if (!paciente.getGrupoPacientes().getId().equals(sede.getGrupoPacientes().getId())) {
            throw new PacienteDeOtroGrupoException(paciente.getCodigo(), sede.getNombre());
        }
    }
}
