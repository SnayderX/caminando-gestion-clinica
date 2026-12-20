package com.caminando.historiaclinica.web;

import com.caminando.atencion.web.AtencionResumen;
import com.caminando.cita.web.CitaResumen;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.fisioterapia.web.EvaluacionFisioterapeuticaDetalle;
import com.caminando.paciente.web.PacienteResumen;
import com.caminando.sede.web.SedeResumen;
import java.time.Instant;
import java.util.List;

/**
 * Historia clinica tal como la muestra la pantalla del paciente.
 *
 * <p>{@code ultimaCita}, {@code podologoUltimaCita}, {@code atenciones} y
 * {@code sedesDondeSeAtendio} se derivan de Cita/Atencion en cada consulta,
 * nunca se almacenan (RB-18, ADR-033). {@code ultimaCita} y {@code
 * podologoUltimaCita} (su especialista, ya desnormalizado aqui para quien
 * solo lo necesita a el) son nulos si el paciente nunca tuvo ninguna cita, de
 * cualquier estado; {@code atenciones} nunca es nula (vacia si no hay
 * ninguna) y solo trae atenciones reales, no citas canceladas ni
 * inasistencias; {@code sedesDondeSeAtendio} tampoco (RB-23), distinta de la
 * sede de registro del paciente, que no cambia nunca.
 *
 * <p>{@code inasistenciasRecientes} cuenta las inasistencias del paciente en
 * los ultimos {@code mesesInasistencias} meses (la misma ventana que los
 * avisos de la Agenda, fijada en Parametros, ADR-112); es informativo, no
 * dispara ningun aviso aqui.
 *
 * <p>Desde Fase 2 (ADR-097) trae tambien los {@code antecedentes} (nunca
 * nulos: listas vacias y textos nulos si nadie los registro) y la {@code
 * evaluacionPodologica}, nula hasta que el Especialista la abra. La {@code
 * evaluacionFisioterapeutica} (RF-25) sigue la misma regla; los planes de
 * tratamiento se consultan aparte, en {@code /planes-tratamiento}.
 */
public record HistoriaClinicaDetalle(
        Long id,
        PacienteResumen paciente,
        Instant abiertaEn,
        CitaResumen ultimaCita,
        /**
         * La cita mas reciente que ya empezo (reunion del 2026-09-04): nueva
         * cita avisa si quedo No asistio, Cancelada o No confirmada. Nula si
         * el paciente no tuvo ninguna todavia.
         */
        CitaResumen ultimaCitaPasada,
        EspecialistaResumen podologoUltimaCita,
        List<AtencionResumen> atenciones,
        List<SedeResumen> sedesDondeSeAtendio,
        int inasistenciasRecientes,
        int mesesInasistencias,
        /** Umbral de Parametros (ADR-112) y si el paciente ya lo alcanzo (reunion del 2026-09-04). */
        int umbralInasistencias,
        boolean inasistenciasRecurrentes,
        AntecedentesDetalle antecedentes,
        EvaluacionPodologicaDetalle evaluacionPodologica,
        EvaluacionFisioterapeuticaDetalle evaluacionFisioterapeutica) {}
