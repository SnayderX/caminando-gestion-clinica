package com.caminando.audit;

import com.caminando.audit.web.CatalogoAuditoria;
import com.caminando.audit.web.PaginaAuditoria;
import com.caminando.audit.web.RegistroAuditoriaResumen;
import com.caminando.security.ContextoSeguridad;
import java.time.Instant;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Punto unico para registrar acciones relevantes (RF-22, ADR-027) y, desde
 * ADR-109, para consultarlas (CU-20).
 *
 * <p>El registro se escribe dentro de la transaccion de la accion auditada: si
 * la accion no llega a confirmarse, tampoco queda constancia de algo que no
 * ocurrio.
 */
@Service
public class ServicioAuditoria {

    /** Un dia de mostrador cabe en una pagina; el tope evita pedir el registro entero. */
    private static final int TAMANO_POR_DEFECTO = 50;
    private static final int TAMANO_MAXIMO = 200;

    private final RegistroAuditoriaRepository registros;
    private final ContextoSeguridad contexto;

    public ServicioAuditoria(RegistroAuditoriaRepository registros, ContextoSeguridad contexto) {
        this.registros = registros;
        this.contexto = contexto;
    }

    /**
     * Deja constancia de una accion sobre un recurso.
     *
     * @param accion que se hizo, en mayusculas y sin espacios (por ejemplo
     *     {@code DOCUMENTO_CLINICO_ELIMINADO})
     * @param tipoRecurso sobre que tipo de recurso, sin clave foranea (ADR-035)
     * @param idRecurso identificador del recurso afectado
     * @param detalle informacion legible adicional; puede ser nulo
     */
    @Transactional
    public void registrar(String accion, String tipoRecurso, Long idRecurso, String detalle) {
        registros.save(new RegistroAuditoria(
                Instant.now(),
                contexto.exigirUsuarioActual().getUsername(),
                accion,
                tipoRecurso,
                idRecurso,
                detalle));
    }

    /**
     * Acciones registradas, mas reciente primero. Todos los filtros son
     * opcionales; el rango vacio equivale a todo el registro. El alcance por
     * rol lo exige el controlador: el registro no tiene sede (ADR-082).
     */
    @Transactional(readOnly = true)
    public PaginaAuditoria buscar(
            Instant desde,
            Instant hasta,
            String identificadorAcceso,
            String accion,
            String tipoRecurso,
            Long idRecurso,
            Integer pagina,
            Integer tamano) {
        Page<RegistroAuditoria> resultado = registros.buscar(
                desde == null ? Instant.EPOCH : desde,
                hasta == null ? Instant.now().plusSeconds(60) : hasta,
                patron(identificadorAcceso),
                normalizar(accion),
                normalizar(tipoRecurso),
                idRecurso,
                paginacion(pagina, tamano));
        return new PaginaAuditoria(
                resultado.getContent().stream().map(ServicioAuditoria::aResumen).toList(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages());
    }

    @Transactional(readOnly = true)
    public CatalogoAuditoria catalogo() {
        return new CatalogoAuditoria(registros.accionesDistintas(), registros.tiposRecursoDistintos());
    }

    private static RegistroAuditoriaResumen aResumen(RegistroAuditoria registro) {
        return new RegistroAuditoriaResumen(
                registro.getId(),
                registro.getOcurridoEn(),
                registro.getIdentificadorAcceso(),
                registro.getAccion(),
                registro.getTipoRecurso(),
                registro.getIdRecurso(),
                registro.getDetalle());
    }

    private static Pageable paginacion(Integer pagina, Integer tamano) {
        int numero = pagina == null || pagina < 0 ? 0 : pagina;
        int elementos = tamano == null || tamano < 1 ? TAMANO_POR_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
        return PageRequest.of(numero, elementos);
    }

    /** Texto en blanco equivale a no filtrar. */
    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }

    /** Fragmento del identificador, en minusculas y con comodines a ambos lados. */
    private static String patron(String texto) {
        String limpio = normalizar(texto);
        return limpio == null ? null : "%" + limpio.toLowerCase(Locale.ROOT) + "%";
    }
}
