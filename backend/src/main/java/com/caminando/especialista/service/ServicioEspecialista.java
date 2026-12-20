package com.caminando.especialista.service;

import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.mapper.EspecialistaMapper;
import com.caminando.especialista.repository.EspecialidadRepository;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.especialista.web.EspecialidadResumen;
import com.caminando.especialista.web.EspecialistaDetalle;
import com.caminando.especialista.web.EspecialistaListado;
import com.caminando.especialista.web.SolicitudCrearEspecialista;
import com.caminando.especialista.web.SolicitudEditarEspecialista;
import com.caminando.security.ContextoSeguridad;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.usuario.domain.Rol;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.RolRepository;
import com.caminando.usuario.repository.UsuarioRepository;
import com.caminando.usuario.service.ServicioUsuario;
import com.caminando.usuario.web.SolicitudCrearUsuario;
import com.caminando.usuario.web.UsuarioDetalle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion de especialistas (RF-04, CU-04; ADR-094). La ejecutan el
 * Administrador (RB-17) y el Jefe de area en su sede (ADR-123), con las mismas
 * reglas de alcance que las cuentas: las aplica {@code ServicioUsuario}.
 *
 * <p>Un especialista es su cuenta mas un perfil profesional (ADR-090): darlo
 * de alta crea la cuenta con el rol Especialista, y sus sedes de atencion
 * (RB-05) son tambien las de acceso de la cuenta (RB-04); este servicio
 * escribe las dos relaciones a la vez para que no diverjan. No hay baja: se
 * desactiva la cuenta, como cualquier otra (ADR-093).
 */
@Service
public class ServicioEspecialista {

    private static final Sort ESPECIALIDADES_POR_NOMBRE = Sort.by(Sort.Direction.ASC, "nombre");

    private final EspecialistaRepository especialistas;
    private final EspecialidadRepository especialidades;
    private final SedeRepository sedes;
    private final RolRepository roles;
    private final UsuarioRepository usuarios;
    private final ServicioUsuario servicioUsuario;
    private final EspecialistaMapper mapper;
    private final ContextoSeguridad contexto;

    public ServicioEspecialista(
            EspecialistaRepository especialistas,
            EspecialidadRepository especialidades,
            SedeRepository sedes,
            RolRepository roles,
            UsuarioRepository usuarios,
            ServicioUsuario servicioUsuario,
            EspecialistaMapper mapper,
            ContextoSeguridad contexto) {
        this.especialistas = especialistas;
        this.especialidades = especialidades;
        this.sedes = sedes;
        this.roles = roles;
        this.usuarios = usuarios;
        this.servicioUsuario = servicioUsuario;
        this.mapper = mapper;
        this.contexto = contexto;
    }

    /**
     * Crea la cuenta (con el rol Especialista y las sedes elegidas) y el
     * perfil, en la misma transaccion. La cuenta la crea {@code
     * ServicioUsuario}, que ya valida las sedes y el identificador duplicado.
     */
    @Transactional
    public EspecialistaDetalle crear(SolicitudCrearEspecialista solicitud) {
        Rol rolEspecialista = roles.findByNombre(RolSistema.ESPECIALISTA.nombre())
                .orElseThrow(() -> new IllegalStateException("Falta el rol ESPECIALISTA sembrado por V2."));
        UsuarioDetalle cuenta = servicioUsuario.crear(new SolicitudCrearUsuario(
                solicitud.identificadorAcceso(),
                solicitud.contrasena(),
                solicitud.nombres(),
                solicitud.apellidos(),
                List.of(rolEspecialista.getId()),
                solicitud.idsSedes()));
        Usuario usuario = usuarios.findConRolesYSedesById(cuenta.id())
                .orElseThrow(() -> new IllegalStateException("La cuenta recien creada no se encuentra."));

        Especialista especialista = new Especialista(usuario);
        especialista.getSedes().addAll(usuario.getSedes());
        aplicarEspecialidades(especialista, solicitud.idsEspecialidades());
        return mapper.aDetalle(especialistas.save(especialista));
    }

    /** Listado, filtrado por sede cuando se indica (RB-05). Incluye a los inactivos, con su estado. */
    @Transactional(readOnly = true)
    public List<EspecialistaListado> buscar(Long idSede) {
        return especialistas.buscar(idSede).stream().map(mapper::aListado).toList();
    }

    @Transactional(readOnly = true)
    public EspecialistaDetalle consultar(Long id) {
        Especialista especialista = obtenerConDetalle(id);
        if (!servicioUsuario.esVisiblePara(especialista.getUsuario(), contexto.exigirUsuarioActual())) {
            throw new AccessDeniedException("El especialista no es de su sede.");
        }
        return mapper.aDetalle(especialista);
    }

    /** Nombre, sedes (de atencion y de acceso a la vez) y especialidades. Las credenciales no se tocan aqui. */
    @Transactional
    public EspecialistaDetalle editar(Long id, SolicitudEditarEspecialista solicitud) {
        Especialista especialista = obtenerConDetalle(id);
        Usuario usuario = servicioUsuario.obtenerGestionable(especialista.getUsuario().getId());
        Set<Long> actuales = usuario.getSedes().stream().map(Sede::getId).collect(Collectors.toSet());
        List<Sede> elegidas = resolverSedes(servicioUsuario.sedesPermitidas(actuales, solicitud.idsSedes()));
        usuario.setNombres(solicitud.nombres());
        usuario.setApellidos(solicitud.apellidos());

        usuario.getSedes().clear();
        usuario.getSedes().addAll(elegidas);
        especialista.getSedes().clear();
        especialista.getSedes().addAll(elegidas);

        aplicarEspecialidades(especialista, solicitud.idsEspecialidades());
        return mapper.aDetalle(especialista);
    }

    /** No existe eliminacion de especialistas: solo se desactiva su cuenta (ADR-090). */
    @Transactional
    public EspecialistaDetalle activar(Long id) {
        Especialista especialista = obtenerConDetalle(id);
        servicioUsuario.activar(especialista.getUsuario().getId());
        return mapper.aDetalle(especialista);
    }

    @Transactional
    public EspecialistaDetalle desactivar(Long id) {
        Especialista especialista = obtenerConDetalle(id);
        servicioUsuario.desactivar(especialista.getUsuario().getId());
        return mapper.aDetalle(especialista);
    }

    /** Especialista con sus sedes y especialidades cargadas, para que otros modulos lo validen. */
    @Transactional(readOnly = true)
    public Especialista obtenerConDetalle(Long id) {
        return especialistas.findConDetalleById(id).orElseThrow(() -> new EspecialistaNoEncontradoException(id));
    }

    /** Catalogo de especialidades (ADR-060), para el formulario. */
    @Transactional(readOnly = true)
    public List<EspecialidadResumen> listarEspecialidades() {
        return especialidades.findAll(ESPECIALIDADES_POR_NOMBRE).stream().map(EspecialidadResumen::desde).toList();
    }

    private List<Sede> resolverSedes(List<Long> idsSedes) {
        List<Sede> resueltas = new ArrayList<>();
        for (Long idSede : idsSedes) {
            resueltas.add(sedes.findById(idSede).orElseThrow(() -> new SedeNoEncontradaException(idSede)));
        }
        return resueltas;
    }

    private void aplicarEspecialidades(Especialista especialista, List<Long> idsEspecialidades) {
        especialista.getEspecialidades().clear();
        for (Long idEspecialidad : idsEspecialidades) {
            Especialidad especialidad = especialidades.findById(idEspecialidad)
                    .orElseThrow(() -> new EspecialidadNoEncontradaException(idEspecialidad));
            especialista.getEspecialidades().add(especialidad);
        }
    }
}
