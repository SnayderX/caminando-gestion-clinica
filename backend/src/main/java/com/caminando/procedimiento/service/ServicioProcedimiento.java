package com.caminando.procedimiento.service;

import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.repository.EspecialidadRepository;
import com.caminando.especialista.service.EspecialidadNoEncontradaException;
import com.caminando.inventario.domain.InsumoCantidad;
import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.inventario.web.InsumoSolicitud;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.procedimiento.mapper.ProcedimientoMapper;
import com.caminando.procedimiento.repository.ProcedimientoRepository;
import com.caminando.procedimiento.web.ProcedimientoDetalle;
import com.caminando.procedimiento.web.SolicitudGuardarProcedimiento;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catalogo de procedimientos (RF-23, CU-17; ADR-097). Solo el Administrador
 * lo escribe (RB-17); esa regla se declara en {@code ProcedimientoController}.
 * No hay eliminacion: se desactiva, porque las atenciones pasadas lo
 * referencian.
 */
@Service
public class ServicioProcedimiento {

    /**
     * Indice unico del nombre en todo el catalogo, creado por {@code
     * V23__procedimiento_varias_especialidades.sql}: el mismo procedimiento es
     * una sola fila con varias especialidades (reunion del 2026-09-04).
     */
    private static final String INDICE_NOMBRE = "uq_procedimiento_nombre";

    private final ProcedimientoRepository procedimientos;
    private final EspecialidadRepository especialidades;
    private final ServicioInventario inventario;
    private final ProcedimientoMapper mapper;

    public ServicioProcedimiento(
            ProcedimientoRepository procedimientos,
            EspecialidadRepository especialidades,
            ServicioInventario inventario,
            ProcedimientoMapper mapper) {
        this.procedimientos = procedimientos;
        this.especialidades = especialidades;
        this.inventario = inventario;
        this.mapper = mapper;
    }

    @Transactional
    public ProcedimientoDetalle crear(SolicitudGuardarProcedimiento solicitud) {
        Procedimiento procedimiento = new Procedimiento(solicitud.nombre(), especialidades(solicitud.idsEspecialidades()));
        aplicar(procedimiento, solicitud);
        return mapper.aDetalle(guardar(procedimiento));
    }

    /** Catalogo, por especialidad si se indica; los inactivos solo si se piden. */
    @Transactional(readOnly = true)
    public List<ProcedimientoDetalle> buscar(Long idEspecialidad, boolean incluirInactivos) {
        return procedimientos.buscar(idEspecialidad, incluirInactivos).stream().map(mapper::aDetalle).toList();
    }

    @Transactional(readOnly = true)
    public ProcedimientoDetalle consultar(Long id) {
        return mapper.aDetalle(obtener(id));
    }

    @Transactional
    public ProcedimientoDetalle editar(Long id, SolicitudGuardarProcedimiento solicitud) {
        Procedimiento procedimiento = obtener(id);
        procedimiento.setNombre(solicitud.nombre());
        procedimiento.reemplazarEspecialidades(especialidades(solicitud.idsEspecialidades()));
        aplicar(procedimiento, solicitud);
        return mapper.aDetalle(guardar(procedimiento));
    }

    @Transactional
    public ProcedimientoDetalle activar(Long id) {
        Procedimiento procedimiento = obtener(id);
        procedimiento.setActivo(true);
        return mapper.aDetalle(procedimiento);
    }

    @Transactional
    public ProcedimientoDetalle desactivar(Long id) {
        Procedimiento procedimiento = obtener(id);
        procedimiento.setActivo(false);
        return mapper.aDetalle(procedimiento);
    }

    /** Entidad con su especialidad, para que la atencion valide RB-27. */
    @Transactional(readOnly = true)
    public Procedimiento obtener(Long id) {
        return procedimientos.findConEspecialidadById(id).orElseThrow(() -> new ProcedimientoNoEncontradoException(id));
    }

    /** Todas deben existir; una repetida en la solicitud cuenta una vez. */
    private List<Especialidad> especialidades(List<Long> ids) {
        return ids.stream()
                .distinct()
                .map(id -> especialidades.findById(id).orElseThrow(() -> new EspecialidadNoEncontradaException(id)))
                .toList();
    }

    /** Reemplaza los insumos enteros (RB-28): solo productos activos que sirvan como insumo. */
    private void aplicar(Procedimiento procedimiento, SolicitudGuardarProcedimiento solicitud) {
        procedimiento.setDuracionSugeridaMinutos(solicitud.duracionSugeridaMinutos());
        procedimiento.setPrecioReferencia(solicitud.precioReferencia());
        procedimiento.getInsumos().clear();
        ServicioInventario.agrupar(solicitud.insumos()).forEach((idProducto, cantidad) -> {
            Producto producto = inventario.obtener(idProducto);
            ServicioInventario.exigirInsumoAplicable(producto);
            procedimiento.getInsumos().add(new InsumoCantidad(producto, cantidad));
        });
    }

    /** Vacia la sesion para que el indice unico se evalue aqui (mismo patron que Usuario y Paciente). */
    private Procedimiento guardar(Procedimiento procedimiento) {
        try {
            return procedimientos.saveAndFlush(procedimiento);
        } catch (DataIntegrityViolationException e) {
            for (Throwable causa = e; causa != null && causa.getCause() != causa; causa = causa.getCause()) {
                if (causa.getMessage() != null && causa.getMessage().contains(INDICE_NOMBRE)) {
                    throw new ProcedimientoDuplicadoException(procedimiento.getNombre());
                }
            }
            throw e;
        }
    }
}
