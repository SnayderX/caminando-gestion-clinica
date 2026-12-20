package com.caminando.fisioterapia.mapper;

import com.caminando.atencion.domain.Atencion;
import com.caminando.cita.domain.Cita;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.fisioterapia.domain.EvaluacionFisioterapeutica;
import com.caminando.fisioterapia.domain.PlanTratamiento;
import com.caminando.fisioterapia.domain.SesionTratamiento;
import com.caminando.fisioterapia.web.EvaluacionFisioterapeuticaDetalle;
import com.caminando.fisioterapia.web.PlanTratamientoDetalle;
import com.caminando.fisioterapia.web.SesionDetalle;
import java.util.List;
import org.springframework.stereotype.Component;

/** Traduccion entre las entidades de Fisioterapia y los objetos de la API. */
@Component
public class FisioterapiaMapper {

    public EvaluacionFisioterapeuticaDetalle aEvaluacion(EvaluacionFisioterapeutica evaluacion) {
        return new EvaluacionFisioterapeuticaDetalle(
                evaluacion.getId(),
                evaluacion.getFecha(),
                EspecialistaResumen.desde(evaluacion.getEspecialista()),
                evaluacion.getMotivo(),
                evaluacion.getZonaAfectada(),
                evaluacion.getInicioEvolucion(),
                evaluacion.getDolor(),
                evaluacion.getRangoMovimiento(),
                evaluacion.getFuerzaMuscular(),
                evaluacion.getPruebasFuncionales(),
                evaluacion.getObjetivo(),
                evaluacion.getSesionesPrevistas(),
                evaluacion.getUpdatedAt());
    }

    /** @param sesiones las del plan, por numero ascendente; nunca nula */
    public PlanTratamientoDetalle aDetalle(PlanTratamiento plan, List<SesionTratamiento> sesiones) {
        return new PlanTratamientoDetalle(
                plan.getId(),
                EspecialistaResumen.desde(plan.getEspecialista()),
                plan.getObjetivo(),
                plan.getSesionesPrevistas(),
                sesiones.size(),
                plan.getFechaInicio(),
                plan.getEstado().name(),
                plan.getMotivoCierre(),
                plan.getCerradoEn(),
                plan.getCerradoPor() == null ? null : plan.getCerradoPor().getNombreParaMostrar(),
                sesiones.stream().map(this::aSesion).toList(),
                plan.getCreatedAt());
    }

    /** El dolor es el de la atencion (ADR-099): la curva del plan se dibuja con el. */
    public SesionDetalle aSesion(SesionTratamiento sesion) {
        Atencion atencion = sesion.getAtencion();
        Cita cita = atencion.getCita();
        return new SesionDetalle(
                sesion.getId(),
                sesion.getNumero(),
                cita.getId(),
                cita.getFechaHoraInicio(),
                EspecialistaResumen.desde(cita.getEspecialista()),
                atencion.getDolorInicio(),
                sesion.getEvolucion());
    }
}
