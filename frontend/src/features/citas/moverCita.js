import { modificarCita } from './api.js'
import { horaLegible, localAIso, nombreEspecialista, nombrePaciente } from './citas.js'

/** «08:00» → minutos del dia. */
function minutosDelDiaDe(hhmm) {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}

/**
 * Mueve al instante una cita arrastrada en la rejilla (pedido de la clinica
 * del 2026-12-14: sin confirmacion ni motivo, para que sea rapido). `hora` es
 * `HH:MM` del dia `fecha`. La duracion no cambia; el procedimiento previsto
 * se conserva con el mismo especialista y se quita con otro, como en
 * Reprogramar. Devuelve el mensaje y, si se puede, como deshacerlo.
 */
export async function moverCita({ cita, especialista, hora, fecha, token, permitirCruce = false }) {
  const mismoEspecialista = String(cita.especialista?.id) === String(especialista.id)
  // Una cita sin asignar que se suelta en un podologo se le asigna y conserva
  // lo previsto (decision del 2026-12-10).
  const conservaPrevisto = mismoEspecialista || !cita.especialista
  const quien = cita.estado === 'DISPONIBLE' ? 'la franja libre' : `la cita de ${nombrePaciente(cita.paciente)}`
  await modificarCita(
    cita.id,
    {
      idEspecialista: especialista.id,
      fechaHoraInicio: localAIso(`${fecha}T${hora}`),
      duracionMinutos: cita.duracionMinutos,
      idProcedimientoPrevisto: conservaPrevisto ? (cita.procedimientoPrevisto?.id ?? null) : null,
      permitirCruce,
    },
    token
  )
  const mensaje = `Se movió ${quien} a las ${horaLegible(minutosDelDiaDe(hora))} con ${nombreEspecialista(especialista)}.`
  // Deshacer devuelve tambien una cita sin asignar a «Cualquier podologo»
  // (el backend lo admite desde el 2026-12-15).
  const deshacer = () =>
    modificarCita(
      cita.id,
      {
        idEspecialista: cita.especialista?.id ?? null,
        fechaHoraInicio: cita.fechaHoraInicio,
        duracionMinutos: cita.duracionMinutos,
        idProcedimientoPrevisto: cita.procedimientoPrevisto?.id ?? null,
        especialistaSolicitado: cita.especialista ? (cita.especialistaSolicitado ?? null) : null,
      },
      token
    )
  return { mensaje, deshacer }
}
