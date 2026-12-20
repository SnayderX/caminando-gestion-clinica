package com.caminando.atencion.web;

import java.util.List;

/**
 * Que procedimientos ofrecer primero al registrar la atencion de una cita
 * (pedido del 2026-12-16): el catalogo tiene unos 70 y se buscaban a ojo.
 * Solo ordena; lo que se puede registrar lo sigue validando la atencion.
 *
 * @param delPaquete los que algun paquete activo del paciente puede descontar
 * @param masUsados  los que mas registro el especialista de la cita en los
 *                   ultimos dias (o la sede, si la cita no tiene especialista),
 *                   el mas usado primero
 */
public record ProcedimientosSugeridos(List<Long> delPaquete, List<Long> masUsados) {}
