import { useId, useState } from 'react'
import { useConsulta } from '../../lib/useConsulta.js'
import {
  corregirEspecialistaDeLaAtencion,
  listarEspecialistas,
  modificarCita,
  obtenerAgendaEspecialista,
} from './api.js'
import {
  avisoDeCruce,
  chocaConSuAgenda,
  diaLocalDe,
  finDelDia,
  inicioDelDia,
  nombreEspecialista,
  SIN_ASIGNAR,
} from './citas.js'
import { describirError } from './errores.js'
import { especialistasDeApoyo, origenDeApoyo } from './especialistasDeApoyo.js'

/**
 * Cambiar el especialista de la cita en un paso, a la misma hora y sin motivo
 * (pedido de la clinica del 2026-12-14: hacerlo desde la agenda, rapido). El
 * backend valida que no choque con otra cita suya. El procedimiento previsto
 * se quita al cambiar de especialista, como al arrastrar en la rejilla; una
 * cita sin asignar lo conserva.
 *
 * Una cita con paciente tambien puede volver a «Cualquier podologo», sin
 * asignar (pedido de la clinica del 2026-12-15): conserva lo previsto.
 *
 * Con `atendida`, corrige quien atendio una cita ya atendida (2026-12-16):
 * sin «Cualquier podologo» y con el aviso de cruce de siempre.
 */
export default function CambiarEspecialista({ cita, token, ocupado, ejecutar, confirmar, atendida = false }) {
  const idCampo = useId()
  const [verApoyo, setVerApoyo] = useState(false)
  const { datos } = useConsulta(
    (senal) =>
      Promise.all([
        listarEspecialistas({ idSede: cita.sede.id }, token, senal),
        listarEspecialistas({}, token, senal),
      ]).then(([deLaSede, todos]) => ({
        deLaSede: deLaSede.filter((uno) => uno.activo !== false),
        deApoyo: especialistasDeApoyo(todos, deLaSede),
      })),
    [cita.sede.id, token],
    { traducir: describirError }
  )

  const actual = cita.especialista?.id != null ? String(cita.especialista.id) : ''
  const opciones = datos ? [...datos.deLaSede, ...(verApoyo ? datos.deApoyo : [])] : []
  // El actual siempre en la lista, aunque sea de apoyo y no se esten viendo.
  if (cita.especialista && !opciones.some((uno) => String(uno.id) === actual)) {
    opciones.push(cita.especialista)
  }

  // «Libre» u «Ocupado» al lado de cada uno (pedido del 2026-12-16), con su
  // agenda de ese dia en todas sus sedes. Si una falla, ese queda sin marca:
  // el backend igual avisa del cruce al cambiar.
  const idsOpciones = opciones.map((uno) => uno.id).filter((id) => String(id) !== actual)
  const dia = diaLocalDe(cita.fechaHoraInicio)
  const { datos: ocupacion } = useConsulta(
    (senal) =>
      Promise.all(
        idsOpciones.map((idEspecialista) =>
          obtenerAgendaEspecialista(
            { idEspecialista, desde: inicioDelDia(dia), hasta: finDelDia(dia) },
            token,
            senal
          )
            .then((agenda) => [idEspecialista, chocaConSuAgenda(agenda.citas, cita)])
            .catch(() => [idEspecialista, null])
        )
      ).then((pares) => new Map(pares)),
    [idsOpciones, dia, cita.id, cita.fechaHoraInicio, cita.fechaHoraFin, token],
    { activa: idsOpciones.length > 0, conservarAlRecargar: true }
  )
  const marcaDe = (id) => {
    if (String(id) === actual) return atendida ? ' · Registrado ahora' : ' · Atiende ahora'
    const choca = ocupacion?.get(id)
    if (choca === true) return ' · Ocupado a esa hora'
    if (choca === false) return ' · Libre'
    return ''
  }

  // Una franja libre (sin paciente) necesita especialista: no se ofrece.
  const admiteSinAsignar = Boolean(cita.paciente) && !atendida

  function cambiar(idNuevo) {
    if (idNuevo === actual || (!idNuevo && !admiteSinAsignar)) return
    const aSinAsignar = !idNuevo
    const cuerpo = atendida
      ? { idEspecialista: Number(idNuevo) }
      : {
          idEspecialista: aSinAsignar ? null : Number(idNuevo),
          fechaHoraInicio: cita.fechaHoraInicio,
          duracionMinutos: cita.duracionMinutos,
          idProcedimientoPrevisto: cita.especialista && !aSinAsignar ? null : (cita.procedimientoPrevisto?.id ?? null),
        }
    const enviar = (datos) =>
      atendida ? corregirEspecialistaDeLaAtencion(cita.id, datos, token) : modificarCita(cita.id, datos, token)
    ejecutar(async () => {
      try {
        return await enviar(cuerpo)
      } catch (causa) {
        // Ya tiene otra cita a esa hora: se cambia igual solo si lo confirman (2026-12-15).
        if (causa?.codigo !== 'cita_superpuesta' || !confirmar) throw causa
        const elegido = opciones.find((uno) => String(uno.id) === idNuevo)
        if (!(await confirmar(avisoDeCruce(elegido)))) return cita
        return enviar({ ...cuerpo, permitirCruce: true })
      }
    })
  }

  return (
    <div className="campo citas__cambiar-especialista">
      <label className="campo__etiqueta" htmlFor={`${idCampo}-especialista`}>
        {atendida ? 'Quién la atendió' : 'Quién atiende'}
      </label>
      <select
        id={`${idCampo}-especialista`}
        className="selector"
        value={actual}
        disabled={ocupado || !datos}
        onChange={(evento) => cambiar(evento.target.value)}
      >
        {(admiteSinAsignar || !cita.especialista) && (
          <option value="">{SIN_ASIGNAR.especialidades[0]} (sin asignar)</option>
        )}
        {opciones.map((uno) => {
          const deLaSede = !datos || datos.deLaSede.some((otro) => otro.id === uno.id)
          const origen = deLaSede ? null : origenDeApoyo(uno)
          return (
            <option key={uno.id} value={uno.id}>
              {nombreEspecialista(uno)}
              {origen ? ` · ${origen}` : ''}
              {marcaDe(uno.id)}
            </option>
          )
        })}
      </select>
      <label className="casilla">
        <input
          type="checkbox"
          checked={verApoyo}
          disabled={ocupado}
          onChange={(evento) => setVerApoyo(evento.target.checked)}
        />
        Ver especialistas de otras sedes (vienen de apoyo)
      </label>
      {atendida ? (
        <p className="campo__ayuda">
          Si la atención se registró con el especialista equivocado, elige quién la atendió de verdad. La atención y
          el cobro no cambian; queda en el historial.
        </p>
      ) : (
        <p className="campo__ayuda">
          Cambia solo quién atiende: la fecha y la hora siguen igual. «Libre» es que no tiene otra cita a esa
          hora.
          {cita.especialista && cita.procedimientoPrevisto && ' El procedimiento previsto se quita.'}
        </p>
      )}
    </div>
  )
}
