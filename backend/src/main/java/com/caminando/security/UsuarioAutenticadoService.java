package com.caminando.security;

import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga el usuario y su autorizacion desde la base de datos.
 *
 * <p>Se consulta tanto en el login como en cada peticion con token, de modo que
 * las bajas de usuario y los cambios de rol o de sede tengan efecto inmediato
 * sin esperar a que caduque el JWT.
 */
@Service
public class UsuarioAutenticadoService implements UserDetailsService {

    private final UsuarioRepository usuarios;
    private final EspecialistaRepository especialistas;

    public UsuarioAutenticadoService(UsuarioRepository usuarios, EspecialistaRepository especialistas) {
        this.usuarios = usuarios;
        this.especialistas = especialistas;
    }

    /**
     * Un identificador inexistente no deshace la transaccion del login, que
     * tiene que confirmar el intento fallido (decision del 2026-12-12).
     */
    @Override
    @Transactional(readOnly = true, noRollbackFor = UsernameNotFoundException.class)
    public UsuarioAutenticado loadUserByUsername(String identificadorAcceso) {
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificadorAcceso)
                .map(this::desde)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales invalidas."));
    }

    @Transactional(readOnly = true)
    public UsuarioAutenticado porId(Long id) {
        return usuarios.findConAutorizacionById(id)
                .map(this::desde)
                .orElseThrow(() -> new UsernameNotFoundException("El usuario del token ya no existe."));
    }

    /** Con los grupos de las sedes donde atiende como especialista, si lo es (ADR-127). */
    private UsuarioAutenticado desde(Usuario usuario) {
        Set<Long> gruposComoEspecialista = especialistas.findByUsuario_Id(usuario.getId())
                .map(especialista -> especialista.getSedes().stream()
                        .map(sede -> sede.getGrupoPacientes().getId())
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
        return UsuarioAutenticado.desde(usuario, gruposComoEspecialista);
    }
}
