package com.caminando.historiaclinica.mapper;

import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.mapper.AtencionMapper;
import com.caminando.cita.domain.Cita;
import com.caminando.cita.mapper.CitaMapper;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.fisioterapia.domain.EvaluacionFisioterapeutica;
import com.caminando.fisioterapia.mapper.FisioterapiaMapper;
import com.caminando.historiaclinica.domain.AlteracionEnPie;
import com.caminando.historiaclinica.domain.CondicionClinica;
import com.caminando.historiaclinica.domain.EstadoPulsos;
import com.caminando.historiaclinica.domain.EvaluacionPodologica;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.historiaclinica.domain.Pie;
import com.caminando.historiaclinica.domain.Sensibilidad;
import com.caminando.historiaclinica.domain.TipoAlergia;
import com.caminando.historiaclinica.domain.TipoPie;
import com.caminando.historiaclinica.web.AntecedentesDetalle;
import com.caminando.historiaclinica.web.CatalogoItem;
import com.caminando.historiaclinica.web.EvaluacionPodologicaDetalle;
import com.caminando.historiaclinica.web.HistoriaClinicaDetalle;
import com.caminando.paciente.mapper.PacienteMapper;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.web.SedeResumen;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad HistoriaClinica y los objetos de la API. */
@Component
public class HistoriaClinicaMapper {

    private final PacienteMapper pacientes;
    private final AtencionMapper atenciones;
    private final CitaMapper citas;
    private final FisioterapiaMapper fisioterapia;

    public HistoriaClinicaMapper(
            PacienteMapper pacientes, AtencionMapper atenciones, CitaMapper citas, FisioterapiaMapper fisioterapia) {
        this.pacientes = pacientes;
        this.atenciones = atenciones;
        this.citas = citas;
        this.fisioterapia = fisioterapia;
    }

    /**
     * @param ultimaCita la cita mas reciente del paciente, de cualquier
     *     estado (RB-18, ADR-033); nula si nunca tuvo ninguna
     * @param atencionesDelPaciente atenciones reales del paciente, mas
     *     reciente primero; nunca nula
     * @param sedesDondeSeAtendio sedes distintas de sus citas Atendidas (RB-23); nunca nula
     * @param inasistenciasRecientes inasistencias en los ultimos {@code mesesInasistencias} meses
     * @param evaluacion la ficha de evaluacion inicial, o nula si no se abrio
     * @param evaluacionFisioterapeutica la ficha de Fisioterapia (RF-25), o nula si no se abrio
     */
    public HistoriaClinicaDetalle aDetalle(
            HistoriaClinica historia,
            Cita ultimaCita,
            Cita ultimaCitaPasada,
            List<Atencion> atencionesDelPaciente,
            List<Sede> sedesDondeSeAtendio,
            long inasistenciasRecientes,
            int mesesInasistencias,
            int umbralInasistencias,
            EvaluacionPodologica evaluacion,
            EvaluacionFisioterapeutica evaluacionFisioterapeutica) {
        return new HistoriaClinicaDetalle(
                historia.getId(),
                pacientes.aResumen(historia.getPaciente()),
                historia.getCreatedAt(),
                ultimaCita == null ? null : citas.aResumen(ultimaCita),
                ultimaCitaPasada == null ? null : citas.aResumen(ultimaCitaPasada),
                ultimaCita == null ? null : EspecialistaResumen.desde(ultimaCita.getEspecialista()),
                atencionesDelPaciente.stream().map(atenciones::aResumen).toList(),
                sedesDondeSeAtendio.stream().map(SedeResumen::desde).toList(),
                (int) inasistenciasRecientes,
                mesesInasistencias,
                umbralInasistencias,
                inasistenciasRecientes >= umbralInasistencias,
                aAntecedentes(historia),
                evaluacion == null ? null : aEvaluacion(evaluacion),
                evaluacionFisioterapeutica == null ? null : fisioterapia.aEvaluacion(evaluacionFisioterapeutica));
    }

    /** Listas en el orden del catalogo, no en el de insercion del Set. */
    public AntecedentesDetalle aAntecedentes(HistoriaClinica historia) {
        return new AntecedentesDetalle(
                historia.getCondiciones().stream()
                        .sorted(Comparator.comparingInt(CondicionClinica::getOrden))
                        .map(condicion -> new CatalogoItem(condicion.getCodigo(), condicion.getNombre()))
                        .toList(),
                historia.getAlergias().stream()
                        .sorted(Comparator.comparingInt(TipoAlergia::getOrden))
                        .map(alergia -> new CatalogoItem(alergia.getCodigo(), alergia.getNombre()))
                        .toList(),
                historia.getAlergiaOtra(),
                historia.getMedicacionActual(),
                historia.getAntecedentesOtros(),
                historia.getObservaciones(),
                historia.getPeso(),
                historia.getEstatura(),
                historia.getAntecedentesModificadoEn(),
                historia.getAntecedentesModificadoPor() == null
                        ? null
                        : historia.getAntecedentesModificadoPor().getNombreParaMostrar());
    }

    public EvaluacionPodologicaDetalle aEvaluacion(EvaluacionPodologica evaluacion) {
        return new EvaluacionPodologicaDetalle(
                evaluacion.getId(),
                evaluacion.getFecha(),
                EspecialistaResumen.desde(evaluacion.getEspecialista()),
                evaluacion.getMotivoConsulta(),
                evaluacion.getCalzadoHabitual(),
                evaluacion.getActividad(),
                pie(
                        evaluacion,
                        Pie.DERECHO,
                        evaluacion.getTipoPieDerecho(),
                        evaluacion.getAlteracionOtraDerecho(),
                        evaluacion.getPulsosDerecho(),
                        evaluacion.getSensibilidadDerecho()),
                pie(
                        evaluacion,
                        Pie.IZQUIERDO,
                        evaluacion.getTipoPieIzquierdo(),
                        evaluacion.getAlteracionOtraIzquierdo(),
                        evaluacion.getPulsosIzquierdo(),
                        evaluacion.getSensibilidadIzquierdo()),
                evaluacion.getRiesgoPieDiabetico().name(),
                evaluacion.getPielUnas(),
                evaluacion.getMarcha(),
                evaluacion.getDiagnosticoInicial(),
                evaluacion.getPlanInicial(),
                evaluacion.getUpdatedAt());
    }

    private static EvaluacionPodologicaDetalle.PieDetalle pie(
            EvaluacionPodologica evaluacion,
            Pie pie,
            TipoPie tipo,
            String otra,
            EstadoPulsos pulsos,
            Sensibilidad sensibilidad) {
        List<String> alteraciones = evaluacion.getAlteraciones().stream()
                .filter(alteracion -> alteracion.getPie() == pie)
                .map(AlteracionEnPie::getAlteracion)
                .sorted()
                .map(Enum::name)
                .toList();
        return new EvaluacionPodologicaDetalle.PieDetalle(
                tipo == null ? null : tipo.name(),
                alteraciones,
                otra,
                pulsos == null ? null : pulsos.name(),
                sensibilidad == null ? null : sensibilidad.name());
    }
}
