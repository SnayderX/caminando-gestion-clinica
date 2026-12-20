package com.caminando.caja.web;

import com.caminando.pago.domain.MetodoPago;
import java.math.BigDecimal;

/** Lo cobrado por un metodo de pago (RB-26) en el dia: cuantos pagos vigentes y cuanto suman. */
public record TotalPorMetodo(MetodoPago metodo, String etiqueta, int cantidad, BigDecimal monto) {}
