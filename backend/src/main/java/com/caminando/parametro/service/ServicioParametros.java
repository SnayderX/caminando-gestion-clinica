package com.caminando.parametro.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.parametro.domain.Parametro;
import com.caminando.parametro.repository.ParametroRepository;
import com.caminando.parametro.web.ParametrosDetalle;
import com.caminando.parametro.web.SolicitudActualizarParametros;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Parametros del sistema (RF-13, ADR-112): el umbral de inasistencias
 * recurrentes (RB-13), cuantas inasistencias en cuantos meses hacen que un
 * paciente aparezca en los avisos de la Agenda, de Inicio, de nueva cita y de
 * su ficha; y desde ADR-125, con cuantos dias de antelacion una cuota de
 * paquete esta "por vencer".
 *
 * <p>La lectura la usa cualquier modulo que aplique la regla; la
 * actualizacion es del Administrador y se declara en el controlador. Las
 * claves las siembra {@code V25__parametros_sistema.sql}; aqui no se crean
 * ni se borran.
 */
@Service
public class ServicioParametros {

    static final String CLAVE_UMBRAL_INASISTENCIAS = "inasistencias.umbral";
    static final String CLAVE_MESES_INASISTENCIAS = "inasistencias.meses";
    static final String CLAVE_DIAS_AVISO_CUOTA = "cuotas.dias_aviso";

    static final String RECURSO_PARAMETRO = "PARAMETRO";
    static final String ACCION_ACTUALIZADOS = "PARAMETROS_ACTUALIZADOS";

    /** Topes de cordura: por encima el aviso deja de tener sentido. */
    static final int UMBRAL_MAXIMO = 50;
    static final int MESES_MAXIMOS = 60;
    static final int DIAS_AVISO_CUOTA_MAXIMOS = 60;

    /** Aproximacion de "un mes" para no depender de zona horaria al restar meses de un Instant. */
    private static final long DIAS_POR_MES = 30L;

    private final ParametroRepository parametros;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final ServicioAuditoria auditoria;

    public ServicioParametros(
            ParametroRepository parametros,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            ServicioAuditoria auditoria) {
        this.parametros = parametros;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.auditoria = auditoria;
    }

    /** Inasistencias a partir de las cuales el paciente es "recurrente" (RB-13). */
    @Transactional(readOnly = true)
    public int umbralInasistencias() {
        return entero(CLAVE_UMBRAL_INASISTENCIAS);
    }

    /** Meses hacia atras en los que se cuentan las inasistencias (RB-13). */
    @Transactional(readOnly = true)
    public int mesesInasistencias() {
        return entero(CLAVE_MESES_INASISTENCIAS);
    }

    /** Dias antes de su vencimiento en que una cuota pasa a "por vencer" en los avisos (ADR-125). */
    @Transactional(readOnly = true)
    public int diasAvisoCuota() {
        return entero(CLAVE_DIAS_AVISO_CUOTA);
    }

    /** Instante desde el que cuenta una inasistencia "reciente", segun {@link #mesesInasistencias()}. */
    @Transactional(readOnly = true)
    public Instant desdeInasistenciasRecientes() {
        return Instant.now().minus(mesesInasistencias() * DIAS_POR_MES, ChronoUnit.DAYS);
    }

    @Transactional(readOnly = true)
    public ParametrosDetalle consultar() {
        return detalle(porClave());
    }

    /**
     * Cambia los valores a la vez, validados como conjunto, y deja en la
     * auditoria los anteriores y los nuevos.
     */
    @Transactional
    public ParametrosDetalle actualizar(SolicitudActualizarParametros solicitud) {
        exigirEntre(solicitud.umbralInasistencias(), 1, UMBRAL_MAXIMO, "El número de inasistencias");
        exigirEntre(solicitud.mesesInasistencias(), 1, MESES_MAXIMOS, "El número de meses");
        exigirEntre(solicitud.diasAvisoCuota(), 0, DIAS_AVISO_CUOTA_MAXIMOS, "Los días de aviso de una cuota");

        Map<String, Parametro> porClave = porClave();
        Parametro umbral = obligatorio(porClave, CLAVE_UMBRAL_INASISTENCIAS);
        Parametro meses = obligatorio(porClave, CLAVE_MESES_INASISTENCIAS);
        Parametro diasCuota = obligatorio(porClave, CLAVE_DIAS_AVISO_CUOTA);
        String anterior = umbral.getValor() + " inasistencias en " + meses.getValor() + " meses";
        String anteriorCuota = diasCuota.getValor();

        Usuario quien = usuarioActual();
        Instant ahora = Instant.now();
        umbral.actualizar(String.valueOf(solicitud.umbralInasistencias()), quien, ahora);
        meses.actualizar(String.valueOf(solicitud.mesesInasistencias()), quien, ahora);
        diasCuota.actualizar(String.valueOf(solicitud.diasAvisoCuota()), quien, ahora);

        auditoria.registrar(
                ACCION_ACTUALIZADOS,
                RECURSO_PARAMETRO,
                null,
                "Umbral de inasistencias: antes " + anterior + ", ahora " + umbral.getValor()
                        + " inasistencias en " + meses.getValor() + " meses. Días de aviso de una cuota: antes "
                        + anteriorCuota + ", ahora " + diasCuota.getValor() + ".");
        return detalle(porClave);
    }

    // --- Utilidades --------------------------------------------------------------

    private static void exigirEntre(Integer valor, int minimo, int maximo, String nombre) {
        if (valor == null || valor < minimo || valor > maximo) {
            throw new ParametroInvalidoException(
                    nombre + " debe estar entre " + minimo + " y " + maximo + ".");
        }
    }

    private int entero(String clave) {
        Parametro parametro = parametros.findById(clave)
                .orElseThrow(() -> new IllegalStateException("Falta el parámetro " + clave + " sembrado por una migración."));
        return Integer.parseInt(parametro.getValor());
    }

    private Map<String, Parametro> porClave() {
        List<Parametro> todos = parametros.findAllConActualizadoPor();
        return todos.stream().collect(Collectors.toMap(Parametro::getClave, Function.identity()));
    }

    private static Parametro obligatorio(Map<String, Parametro> porClave, String clave) {
        Parametro parametro = porClave.get(clave);
        if (parametro == null) {
            throw new IllegalStateException("Falta el parámetro " + clave + " sembrado por una migración.");
        }
        return parametro;
    }

    /** El "quien y cuando" es el mas reciente: se cambian juntos, pero por si acaso. */
    private static ParametrosDetalle detalle(Map<String, Parametro> porClave) {
        Parametro umbral = obligatorio(porClave, CLAVE_UMBRAL_INASISTENCIAS);
        Parametro meses = obligatorio(porClave, CLAVE_MESES_INASISTENCIAS);
        Parametro diasCuota = obligatorio(porClave, CLAVE_DIAS_AVISO_CUOTA);
        Parametro ultimo = masReciente(masReciente(umbral, meses), diasCuota);
        return new ParametrosDetalle(
                Integer.parseInt(umbral.getValor()),
                Integer.parseInt(meses.getValor()),
                Integer.parseInt(diasCuota.getValor()),
                ultimo == null || ultimo.getActualizadoPor() == null
                        ? null
                        : ultimo.getActualizadoPor().getNombreParaMostrar(),
                ultimo == null ? null : ultimo.getActualizadoEn());
    }

    private static Parametro masReciente(Parametro uno, Parametro otro) {
        if (uno == null) {
            return otro.getActualizadoEn() == null ? null : otro;
        }
        if (uno.getActualizadoEn() == null) {
            return otro.getActualizadoEn() == null ? null : otro;
        }
        if (otro.getActualizadoEn() == null || uno.getActualizadoEn().isAfter(otro.getActualizadoEn())) {
            return uno;
        }
        return otro;
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
