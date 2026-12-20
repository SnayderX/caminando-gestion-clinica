package com.caminando.fisioterapia.web;

import java.util.List;

/**
 * Los planes de un paciente, mas reciente primero (a lo sumo uno activo).
 * {@code puedeGestionar} adelanta a la pantalla si el usuario autenticado es
 * especialista de Fisioterapia, para no ofrecer botones que el backend va a
 * rechazar; el backend lo aplica igual.
 */
public record PlanesTratamientoDetalle(List<PlanTratamientoDetalle> planes, boolean puedeGestionar) {}
