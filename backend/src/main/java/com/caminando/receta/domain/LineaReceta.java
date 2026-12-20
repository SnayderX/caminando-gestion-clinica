package com.caminando.receta.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Una linea de la receta (RF-16): medicamento, dosis, frecuencia y duracion,
 * todo texto libre porque no hay vademecum. Solo el medicamento es
 * obligatorio. Es un valor: no tiene identidad propia fuera de su receta.
 */
@Embeddable
public class LineaReceta {

    @Column(name = "medicamento", nullable = false)
    private String medicamento;

    @Column(name = "dosis")
    private String dosis;

    @Column(name = "frecuencia")
    private String frecuencia;

    @Column(name = "duracion")
    private String duracion;

    /** Producto de venta del catalogo (decision del 2026-12-10); nulo si es texto libre. */
    @Column(name = "producto_id")
    private Long idProducto;

    /** Cuantas unidades del producto; solo con producto. */
    @Column(name = "cantidad")
    private Integer cantidad;

    protected LineaReceta() {
        // Requerido por JPA.
    }

    public LineaReceta(String medicamento, String dosis, String frecuencia, String duracion) {
        this.medicamento = medicamento;
        this.dosis = dosis;
        this.frecuencia = frecuencia;
        this.duracion = duracion;
    }

    /** Un producto de venta: {@code medicamento} lleva su nombre. */
    public LineaReceta(
            String medicamento, String dosis, String frecuencia, String duracion, Long idProducto, int cantidad) {
        this(medicamento, dosis, frecuencia, duracion);
        this.idProducto = idProducto;
        this.cantidad = cantidad;
    }

    public Long getIdProducto() {
        return idProducto;
    }

    public Integer getCantidad() {
        return cantidad;
    }

    /** «Crema hidratante · cantidad: 2» si es un producto; si no, el medicamento. */
    public String descripcion() {
        return idProducto == null ? medicamento : medicamento + " · cantidad: " + cantidad;
    }

    public String getMedicamento() {
        return medicamento;
    }

    public String getDosis() {
        return dosis;
    }

    public String getFrecuencia() {
        return frecuencia;
    }

    public String getDuracion() {
        return duracion;
    }
}
