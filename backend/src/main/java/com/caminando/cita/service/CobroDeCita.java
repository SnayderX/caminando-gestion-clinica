package com.caminando.cita.service;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.repository.AtencionRepository;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.EstadoCobro;
import com.caminando.pago.domain.TipoPago;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Que se puede cobrar por una cita y en que va su cobro (decisiones del
 * equipo del 2026-09-13, ADR-114). Lo comparten el servicio que cobra y el
 * mapper que lo expone en el detalle, para que la pantalla y el backend
 * cuenten lo mismo.
 *
 * <ul>
 *   <li>Con atencion registrada: el importe congelado de la atencion
 *       (ADR-103), tipo {@code ATENCION}, sin lo que cubre un paquete
 *       (ADR-125). Si lo cubre todo, nada que cobrar.
 *   <li>Sin atencion pero con procedimiento previsto de Biomecanica: el
 *       precio actual de ese procedimiento, tipo {@code ANTICIPO}; la
 *       atencion posterior queda cubierta aunque el precio cambie.
 *   <li>En cualquier otro caso, nada que cobrar todavia.
 * </ul>
 */
@Component
public class CobroDeCita {

    /** Nombre del catalogo sembrado por V23, el mismo que hace visible la cita en todas las sedes. */
    static final String ESPECIALIDAD_CON_ANTICIPO = ServicioCita.ESPECIALIDAD_VISIBLE_EN_TODAS_LAS_SEDES;

    private final AtencionRepository atenciones;

    public CobroDeCita(AtencionRepository atenciones) {
        this.atenciones = atenciones;
    }

    /** Importe y tipo que se cobrarian ahora, o nulo si no hay nada que cobrar. */
    public Cobro calcular(Cita cita) {
        Atencion atencion = atenciones.findByCita_Id(cita.getId()).orElse(null);
        if (atencion != null) {
            // Todo lo cubre un paquete (ADR-125): se paga con sus cuotas, no aqui.
            if (atencion.usaPaquete() && atencion.importeTotal().signum() == 0) {
                return null;
            }
            return new Cobro(TipoPago.ATENCION, atencion.importeTotal());
        }
        if (esDeAnticipo(cita)) {
            BigDecimal precio = cita.getProcedimientoPrevisto().getPrecioReferencia();
            return new Cobro(TipoPago.ANTICIPO, precio == null ? BigDecimal.ZERO : precio);
        }
        return null;
    }

    /** El estado que la pantalla muestra; {@code cobro} es lo que devolvio {@link #calcular}. */
    public EstadoCobro estadoDe(Cita cita, Cobro cobro) {
        if (cita.tienePagoVigente()) {
            return EstadoCobro.PAGADA;
        }
        if (cita.getPago() != null) {
            return EstadoCobro.PAGO_ANULADO;
        }
        return cobro == null ? EstadoCobro.SIN_IMPORTE : EstadoCobro.PENDIENTE_DE_COBRO;
    }

    /** Una cita con procedimiento previsto de Biomecanica se cobra entera al agendarla. */
    public static boolean esDeAnticipo(Cita cita) {
        return cita.getProcedimientoPrevisto() != null
                && cita.getProcedimientoPrevisto().getEspecialidades().stream()
                        .anyMatch(especialidad -> ESPECIALIDAD_CON_ANTICIPO.equals(especialidad.getNombre()));
    }

    /** Tipo e importe original (antes del descuento) de un cobro posible. */
    public record Cobro(TipoPago tipo, BigDecimal importe) {}
}
