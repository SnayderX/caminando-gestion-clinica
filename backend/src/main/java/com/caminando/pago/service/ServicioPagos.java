package com.caminando.pago.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.caja.service.ServicioCierreCaja;
import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.ParteDePago;
import com.caminando.pago.domain.TipoPago;
import com.caminando.pago.repository.PagoRepository;
import com.caminando.security.RolSistema;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pago (RF-17, CU-15; ADR-105, ADR-114). No tiene rutas propias: lo registra
 * y lo anula el modulo que cobra (la venta, la cita), dentro de su
 * transaccion, y ese modulo es quien responde de las reglas por rol y del
 * alcance por sede. Aqui solo se garantiza que un pago nace registrado con
 * su tipo y su descuento validado, que se anula una sola vez y con motivo, y
 * que las dos cosas quedan en la auditoria.
 *
 * <p>Desde ADR-115 tambien comprueba que el dia del pago en su sede no tiene
 * la caja cerrada: si la tiene, solo el Administrador (o el Jefe de area de
 * la sede, ADR-123) registra o anula, y la auditoria lo dice.
 */
@Service
public class ServicioPagos {

    static final String RECURSO_PAGO = "PAGO";
    static final String ACCION_REGISTRADO = "PAGO_REGISTRADO";
    static final String ACCION_ANULADO = "PAGO_ANULADO";


    private final PagoRepository pagos;
    private final ServicioAuditoria auditoria;
    private final ServicioCierreCaja caja;

    public ServicioPagos(PagoRepository pagos, ServicioAuditoria auditoria, ServicioCierreCaja caja) {
        this.pagos = pagos;
        this.auditoria = auditoria;
        this.caja = caja;
    }

    /** Pago sin descuento por el importe entero (la venta, ADR-105). El concepto puede completarse despues. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Pago registrar(
            Sede sede, TipoPago tipo, BigDecimal importe, MetodoPago metodo, String concepto, Usuario quien, Instant cuando) {
        return registrar(sede, tipo, importe, null, null, metodo, concepto, quien, cuando);
    }

    /**
     * Pago con descuento opcional (decisiones del equipo del 2026-09-13,
     * ADR-114): sin limite, con motivo obligatorio, nunca por encima del
     * importe. {@code descuento} nulo equivale a cero.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Pago registrar(
            Sede sede,
            TipoPago tipo,
            BigDecimal importe,
            BigDecimal descuento,
            String motivoDescuento,
            MetodoPago metodo,
            String concepto,
            Usuario quien,
            Instant cuando) {
        return registrarEnPartes(
                sede,
                tipo,
                importe,
                descuento,
                motivoDescuento,
                List.of(new ParteDePago.Datos(metodo, null)),
                concepto,
                quien,
                cuando);
    }

    /**
     * Pago dividido entre metodos (decision del 2026-12-10): parte en efectivo
     * y parte por transferencia, por ejemplo. Una sola parte sin monto es el
     * pago entero con ese metodo; con varias, cada una lleva su monto, mayor
     * que cero, sin repetir metodo, y entre todas suman el importe menos el
     * descuento.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Pago registrarEnPartes(
            Sede sede,
            TipoPago tipo,
            BigDecimal importe,
            BigDecimal descuento,
            String motivoDescuento,
            List<ParteDePago.Datos> partes,
            String concepto,
            Usuario quien,
            Instant cuando) {
        // A dos decimales, como se escribe en soles: la auditoria y la caja leen "S/ 10.00", no "S/ 10".
        BigDecimal rebaja = (descuento == null ? BigDecimal.ZERO : descuento).setScale(2, RoundingMode.HALF_UP);
        importe = importe.setScale(2, RoundingMode.HALF_UP);
        String motivo = motivoDescuento == null || motivoDescuento.isBlank() ? null : motivoDescuento.trim();
        if (rebaja.signum() < 0) {
            throw DescuentoInvalidoException.negativo();
        }
        if (rebaja.compareTo(importe) > 0) {
            throw DescuentoInvalidoException.superaElImporte();
        }
        if (rebaja.signum() > 0 && motivo == null) {
            throw DescuentoInvalidoException.sinMotivo();
        }
        return guardar(sede, tipo, importe, rebaja, rebaja.signum() > 0 ? motivo : null, partes, concepto, quien, cuando);
    }

    /**
     * Pago por el precio que fija Recepcion al cobrar la cita, mas alto o mas
     * bajo que el importe y sin motivo (pedido de la clinica del 2026-12-15).
     * La diferencia queda en el descuento, negativa si se cobro de mas, para
     * que la caja y los reportes vean el importe de la lista y lo cobrado.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Pago registrarConPrecio(
            Sede sede,
            TipoPago tipo,
            BigDecimal importe,
            BigDecimal precio,
            List<ParteDePago.Datos> partes,
            String concepto,
            Usuario quien,
            Instant cuando) {
        importe = importe.setScale(2, RoundingMode.HALF_UP);
        BigDecimal cobrado = precio.setScale(2, RoundingMode.HALF_UP);
        if (cobrado.signum() < 0) {
            throw DescuentoInvalidoException.negativo();
        }
        return guardar(sede, tipo, importe, importe.subtract(cobrado), null, partes, concepto, quien, cuando);
    }

    private Pago guardar(
            Sede sede,
            TipoPago tipo,
            BigDecimal importe,
            BigDecimal rebaja,
            String motivo,
            List<ParteDePago.Datos> partes,
            String concepto,
            Usuario quien,
            Instant cuando) {
        List<ParteDePago.Datos> cuadradas = cuadrar(partes, importe.subtract(rebaja));
        boolean diaCerrado = caja.exigirDiaAbierto(sede, cuando);
        Pago pago = pagos.save(new Pago(sede, tipo, importe, rebaja, motivo, cuadradas, concepto, quien, cuando));
        auditoria.registrar(
                ACCION_REGISTRADO,
                RECURSO_PAGO,
                pago.getId(),
                detalleDeRegistro(pago) + (diaCerrado ? notaDiaCerrado(quien) : ""));
        return pago;
    }

    /** Lo que Recepcion escribio, repartido entre dos pagos del mismo cobro. */
    public record Reparto(List<ParteDePago.Datos> primero, List<ParteDePago.Datos> segundo) {}

    /**
     * Reparte las partes de un cobro entre dos pagos (pedido de la clinica
     * del 2026-12-16: los productos se suman al cobro de la cita). Las partes
     * se validan contra el total como siempre; despues cubren primero el
     * primer importe, en el orden en que llegaron, y lo que sobra va al
     * segundo. El reparto no cambia lo que la caja suma por metodo ni por
     * tipo: solo en que pago queda cada trozo.
     */
    public Reparto repartir(List<ParteDePago.Datos> partes, BigDecimal primero, BigDecimal segundo) {
        primero = primero.setScale(2, RoundingMode.HALF_UP);
        segundo = segundo.setScale(2, RoundingMode.HALF_UP);
        List<ParteDePago.Datos> cuadradas = cuadrar(partes, primero.add(segundo));
        List<ParteDePago.Datos> paraElPrimero = new ArrayList<>();
        List<ParteDePago.Datos> paraElSegundo = new ArrayList<>();
        BigDecimal falta = primero;
        for (ParteDePago.Datos parte : cuadradas) {
            BigDecimal alPrimero = parte.monto().min(falta);
            BigDecimal alSegundo = parte.monto().subtract(alPrimero);
            falta = falta.subtract(alPrimero);
            if (alPrimero.signum() > 0) {
                paraElPrimero.add(new ParteDePago.Datos(parte.metodo(), alPrimero, true));
            }
            if (alSegundo.signum() > 0) {
                paraElSegundo.add(new ParteDePago.Datos(parte.metodo(), alSegundo, true));
            }
        }
        // Un pago de cero (precio cero) lleva el primer metodo, sin monto.
        MetodoPago primerMetodo = cuadradas.get(0).metodo();
        return new Reparto(
                paraElPrimero.isEmpty() ? List.of(new ParteDePago.Datos(primerMetodo, null)) : paraElPrimero,
                paraElSegundo.isEmpty() ? List.of(new ParteDePago.Datos(primerMetodo, null)) : paraElSegundo);
    }

    /** Comprueba las partes y completa el monto de la unica parte que no lo trae. */
    private static final BigDecimal DECIMO = new BigDecimal("0.10");

    private static List<ParteDePago.Datos> cuadrar(List<ParteDePago.Datos> partes, BigDecimal aCobrar) {
        if (partes == null || partes.isEmpty() || partes.stream().anyMatch(parte -> parte.metodo() == null)) {
            throw PartesDePagoInvalidasException.ninguna();
        }
        if (partes.size() == 1 && partes.get(0).monto() == null) {
            return List.of(new ParteDePago.Datos(partes.get(0).metodo(), aCobrar));
        }
        Set<MetodoPago> vistos = EnumSet.noneOf(MetodoPago.class);
        BigDecimal suma = BigDecimal.ZERO;
        List<ParteDePago.Datos> cuadradas = new ArrayList<>(partes.size());
        for (ParteDePago.Datos parte : partes) {
            if (parte.monto() == null || parte.monto().signum() <= 0) {
                throw PartesDePagoInvalidasException.sinMonto();
            }
            if (!vistos.add(parte.metodo())) {
                throw PartesDePagoInvalidasException.metodoRepetido(parte.metodo());
            }
            BigDecimal monto = parte.monto();
            // S/ 1.00 o mas y en decimos (decision del 2026-12-12): sin redondear lo que llega.
            if (!parte.repartida()
                    && (monto.compareTo(BigDecimal.ONE) < 0 || monto.remainder(DECIMO).signum() != 0)) {
                throw PartesDePagoInvalidasException.montoInvalido(monto);
            }
            monto = monto.setScale(2, RoundingMode.HALF_UP);
            suma = suma.add(monto);
            cuadradas.add(new ParteDePago.Datos(parte.metodo(), monto));
        }
        if (suma.compareTo(aCobrar) != 0) {
            throw PartesDePagoInvalidasException.noCuadran(suma, aCobrar);
        }
        return cuadradas;
    }

    /** Anula el pago con motivo; una sola vez (409 si ya lo estaba). No elimina nada. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void anular(Pago pago, String motivo, Usuario quien, Instant cuando) {
        if (pago.estaAnulado()) {
            throw new PagoYaAnuladoException(pago.getId());
        }
        // El dia que se bloquea es el del pago, no el de hoy: anular un cobro de ayer toca la caja de ayer.
        boolean diaCerrado = caja.exigirDiaAbierto(pago.getSede(), pago.getRegistradoEn());
        pago.anular(motivo, quien, cuando);
        auditoria.registrar(
                ACCION_ANULADO,
                RECURSO_PAGO,
                pago.getId(),
                pago.getConcepto() + ": " + pago.getTipo().etiqueta().toLowerCase() + " de "
                        + pago.descripcionMetodo() + " por S/ " + pago.getMonto() + " anulado. " + motivo
                        + (diaCerrado ? notaDiaCerrado(quien) : ""));
    }

    /** Quien opero con la caja cerrada: el Administrador o el Jefe de area de la sede (ADR-115, ADR-123). */
    private static String notaDiaCerrado(Usuario quien) {
        boolean administrador = quien.getRoles().stream()
                .anyMatch(rol -> RolSistema.ADMINISTRADOR.nombre().equals(rol.getNombre()));
        return " Día con caja cerrada: autorizado por el " + (administrador ? "Administrador" : "Jefe de área") + ".";
    }

    /** "Atención por S/ 60.00 con descuento de S/ 10.00 (motivo): Yape por S/ 50.00 en América. Cita 12 · ..." */
    private static String detalleDeRegistro(Pago pago) {
        StringBuilder detalle = new StringBuilder(pago.getTipo().etiqueta())
                .append(" por S/ ").append(pago.getImporteOriginal());
        if (pago.tieneDescuento()) {
            detalle.append(" con descuento de S/ ").append(pago.getDescuento())
                    .append(" (").append(pago.getMotivoDescuento()).append(")");
        } else if (pago.tienePrecioCambiado()) {
            detalle.append(" con el precio cambiado a S/ ").append(pago.getMonto());
        }
        return detalle.append(": ").append(pago.descripcionMetodo())
                .append(" por S/ ").append(pago.getMonto())
                .append(" en ").append(pago.getSede().getNombre())
                .append(". ").append(pago.getConcepto())
                .toString();
    }
}
