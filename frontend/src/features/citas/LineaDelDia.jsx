import { useRef, useState } from 'react'
import {
  etiquetaDeEstado,
  franjaHoraria,
  horaAmPm,
  horaCorta,
  horaDeMinutos,
  horaLegible,
  minutosDelDia,
  ocupaSuFranja,
  quienDeLaCita,
} from './citas.js'

/** «−15 / +15 min» mueven un cuarto de hora. */
const PASO_BOTON = 15

/**
 * Al pulsar o arrastrar, la hora avanza de 5 en 5 minutos: lo bastante fino
 * para que el arrastre se sienta continuo. No hay intervalos fijos (RB-24).
 */
const PASO_ARRASTRE = 5

function minutosDe(hora) {
  if (!/^\d{2}:\d{2}$/.test(hora ?? '')) return null
  const [horas, minutos] = hora.split(':').map(Number)
  return horas * 60 + minutos
}

/**
 * La hora de inicio sobre el dia del especialista (pedido del 2026-12-12):
 * todas sus citas del dia dibujadas en la franja, la cita que se agenda
 * marcada con su duracion y, al pasar el raton, como quedaria.
 *
 * Se pulsa en un hueco o se arrastra la cita (o cualquier punto de la
 * franja) y la hora la sigue de 5 en 5 minutos, con raton o con el dedo.
 * Arrastrar la propia cita la mueve desde donde se agarro, sin saltar.
 *
 * Las citas que ya pasaron sin atenderse (no asistio, sin registrar) no
 * bloquean su franja (ADR-121): se ven en ambar, en contorno, porque ahi se
 * puede registrar a otro paciente pero el especialista tenia algo anotado.
 *
 * Es un atajo de puntero: la franja no se enfoca ni se anuncia. La hora se
 * sigue escribiendo en su campo, y «−15 / +15 min» y las horas libres sirven
 * con el teclado. Elegir una hora ocupada se deja: el aviso de horario
 * ocupado lo dice al guardar.
 */
export default function LineaDelDia({ citas, hora, duracion, esHoy = false, deshabilitado = false, alElegir }) {
  const pista = useRef(null)
  const arrastre = useRef(null)
  const [fantasma, setFantasma] = useState(null)
  const [arrastrando, setArrastrando] = useState(false)

  const delDia = citas.filter((cita) => cita.estado !== 'CANCELADO')
  const bloquea = (cita) => ocupaSuFranja(cita)
  const { desde, hasta } = franjaHoraria(delDia)
  const inicioFranja = desde * 60
  const finFranja = hasta * 60
  const total = finFranja - inicioFranja
  const porcentaje = (minuto) => ((Math.min(Math.max(minuto, inicioFranja), finFranja) - inicioFranja) / total) * 100

  const duracionValida = Number(duracion) > 0 ? Number(duracion) : PASO_BOTON
  const inicioElegido = minutosDe(hora)
  const tramo = (inicio) => ({ inicio, fin: inicio + duracionValida })
  const seCruza = ({ inicio, fin }) =>
    delDia.some(
      (cita) =>
        bloquea(cita) && minutosDelDia(cita.fechaHoraInicio) < fin && minutosDelDia(cita.fechaHoraFin) > inicio
    )
  const coincideConAnotada = ({ inicio, fin }) =>
    delDia.some(
      (cita) =>
        !bloquea(cita) && minutosDelDia(cita.fechaHoraInicio) < fin && minutosDelDia(cita.fechaHoraFin) > inicio
    )
  const elegido = inicioElegido === null ? null : tramo(inicioElegido)
  const ahora = esHoy ? minutosDelDia(new Date().toISOString()) : null

  /** Minuto del dia bajo el puntero, sin redondear. */
  function minutoBajo(evento) {
    const caja = pista.current.getBoundingClientRect()
    const fraccion = Math.min(Math.max((evento.clientX - caja.left) / caja.width, 0), 1)
    return inicioFranja + fraccion * total
  }

  /** Inicio redondeado a 5 minutos y dentro de la franja visible. */
  function ajustarAFranja(minuto) {
    const redondeado = Math.round(minuto / PASO_ARRASTRE) * PASO_ARRASTRE
    return Math.min(Math.max(redondeado, inicioFranja), finFranja - PASO_ARRASTRE)
  }

  /** Solo avisa cuando la hora cambia: arrastrar no re-pinta la pagina en cada pixel. */
  function elegir(minuto) {
    if (arrastre.current && arrastre.current.ultimo === minuto) return
    if (arrastre.current) arrastre.current.ultimo = minuto
    alElegir(horaDeMinutos(minuto))
  }

  function alApretar(evento) {
    if (deshabilitado || (evento.pointerType === 'mouse' && evento.button !== 0)) return
    evento.preventDefault()
    pista.current.setPointerCapture?.(evento.pointerId)
    const bajo = minutoBajo(evento)
    // Si se agarra la propia cita, se arrastra desde ese punto; si no, la cita empieza donde se pulso.
    const agarre = elegido && bajo >= elegido.inicio && bajo <= elegido.fin ? bajo - elegido.inicio : 0
    arrastre.current = { agarre, ultimo: agarre ? inicioElegido : null }
    setArrastrando(true)
    setFantasma(null)
    elegir(ajustarAFranja(bajo - agarre))
  }

  function alMover(evento) {
    if (deshabilitado) return
    if (arrastre.current) {
      elegir(ajustarAFranja(minutoBajo(evento) - arrastre.current.agarre))
      return
    }
    if (evento.pointerType === 'mouse') setFantasma(ajustarAFranja(minutoBajo(evento)))
  }

  function alSoltar() {
    arrastre.current = null
    setArrastrando(false)
  }

  function ajustar(minutos) {
    const base = inicioElegido ?? inicioFranja
    const nuevo = Math.min(Math.max(base + minutos, 0), 24 * 60 - PASO_BOTON)
    alElegir(horaDeMinutos(nuevo))
  }

  const horas = Array.from({ length: hasta - desde + 1 }, (_, indice) => desde + indice)
  const sobreLaCita =
    fantasma !== null && elegido !== null && fantasma >= elegido.inicio && fantasma < elegido.fin

  return (
    <div className="linea-dia">
      <div className="linea-dia__cabecera">
        <p className="linea-dia__resumen">
          {elegido ? (
            <>
              <strong>
                {horaLegible(elegido.inicio)} – {horaLegible(elegido.fin)}
              </strong>
              {seCruza(elegido) ? (
                <span className="linea-dia__resumen-cruza"> · se cruza con otra cita</span>
              ) : coincideConAnotada(elegido) ? (
                <>
                  {' · '}
                  <span className="linea-dia__resumen-anotada">
                    coincide con una cita que no se atendió (no asistió o sin registrar): revisa antes de agendar
                  </span>
                </>
              ) : (
                ' · libre'
              )}
            </>
          ) : (
            'Pulsa o arrastra sobre el día para poner la hora.'
          )}
        </p>
        <div className="linea-dia__ajustes">
          <button
            type="button"
            className="boton boton--secundario linea-dia__ajuste"
            aria-label="Quince minutos antes"
            disabled={deshabilitado || inicioElegido === null}
            onClick={() => ajustar(-PASO_BOTON)}
          >
            −15 min
          </button>
          <button
            type="button"
            className="boton boton--secundario linea-dia__ajuste"
            aria-label="Quince minutos después"
            disabled={deshabilitado}
            onClick={() => ajustar(inicioElegido === null ? 0 : PASO_BOTON)}
          >
            +15 min
          </button>
        </div>
      </div>

      <div
        ref={pista}
        className={[
          'linea-dia__pista',
          deshabilitado && 'linea-dia__pista--deshabilitada',
          arrastrando && 'linea-dia__pista--arrastrando',
          sobreLaCita && 'linea-dia__pista--sobre-la-cita',
        ]
          .filter(Boolean)
          .join(' ')}
        aria-hidden="true"
        data-testid="linea-dia-pista"
        onPointerDown={alApretar}
        onPointerMove={alMover}
        onPointerUp={alSoltar}
        onPointerCancel={alSoltar}
        onLostPointerCapture={alSoltar}
        onPointerLeave={() => setFantasma(null)}
      >
        {horas.map((h) => (
          <span key={h} className="linea-dia__marca" style={{ left: `${porcentaje(h * 60)}%` }}>
            <span className="linea-dia__marca-hora">{horaAmPm(h).replace(':00 ', ' ')}</span>
          </span>
        ))}
        {horas.slice(0, -1).map((h) => (
          <span
            key={`${h}-media`}
            className="linea-dia__marca linea-dia__marca--media"
            style={{ left: `${porcentaje(h * 60 + 30)}%` }}
          />
        ))}

        {ahora !== null && ahora > inicioFranja && (
          <span className="linea-dia__pasado" style={{ width: `${porcentaje(ahora)}%` }} />
        )}

        {delDia.map((cita) => {
          const inicio = minutosDelDia(cita.fechaHoraInicio)
          const fin = minutosDelDia(cita.fechaHoraFin)
          const ocupa = bloquea(cita)
          return (
            <span
              key={cita.id}
              className={`linea-dia__cita${ocupa ? '' : ' linea-dia__cita--no-bloquea'}`}
              data-testid="linea-dia-cita"
              title={`${horaCorta(cita.fechaHoraInicio)} – ${horaCorta(cita.fechaHoraFin)} · ${quienDeLaCita(cita)} · ${etiquetaDeEstado(cita.estado)}${ocupa ? '' : ' (no se atendió: su horario quedó libre)'}`}
              style={{ left: `${porcentaje(inicio)}%`, width: `${porcentaje(fin) - porcentaje(inicio)}%` }}
            >
              <span className="linea-dia__cita-texto">
                <strong>
                  {horaCorta(cita.fechaHoraInicio)}–{horaCorta(cita.fechaHoraFin)}
                </strong>{' '}
                {quienDeLaCita(cita)}
              </span>
            </span>
          )
        })}

        {fantasma !== null && !sobreLaCita && !arrastrando && (
          <span
            className={`linea-dia__tramo linea-dia__tramo--fantasma${
              seCruza(tramo(fantasma)) ? ' linea-dia__tramo--cruza' : ''
            }`}
            style={{
              left: `${porcentaje(fantasma)}%`,
              width: `${porcentaje(fantasma + duracionValida) - porcentaje(fantasma)}%`,
            }}
          >
            <span className="linea-dia__tramo-hora">{horaLegible(fantasma)}</span>
          </span>
        )}

        {elegido && elegido.inicio < finFranja && elegido.fin > inicioFranja && (
          <span
            className={`linea-dia__tramo linea-dia__tramo--elegido${seCruza(elegido) ? ' linea-dia__tramo--cruza' : ''}`}
            style={{
              left: `${porcentaje(elegido.inicio)}%`,
              width: `${porcentaje(elegido.fin) - porcentaje(elegido.inicio)}%`,
            }}
          >
            <span className="linea-dia__tramo-hora">
              {horaLegible(elegido.inicio)} – {horaLegible(elegido.fin)}
            </span>
          </span>
        )}
      </div>

      <p className="linea-dia__leyenda" aria-hidden="true">
        <span className="linea-dia__muestra linea-dia__muestra--ocupada" /> Ocupado
        <span className="linea-dia__muestra linea-dia__muestra--no-bloquea" /> No asistió o sin registrar
        <span className="linea-dia__muestra linea-dia__muestra--elegida" /> Esta cita
        <span className="linea-dia__muestra linea-dia__muestra--cruza" /> Se cruza
      </p>
    </div>
  )
}

/** Duraciones de un clic (pedido del 2026-12-12); el campo admite cualquier otra (RB-24). */
const DURACIONES_RAPIDAS = [15, 30, 45, 60]

export function DuracionRapida({ valor, deshabilitado = false, alElegir }) {
  return (
    <div className="duracion-rapida" role="group" aria-label="Duraciones rápidas">
      {DURACIONES_RAPIDAS.map((minutos) => (
        <button
          key={minutos}
          type="button"
          className="duracion-rapida__opcion"
          aria-pressed={Number(valor) === minutos}
          disabled={deshabilitado}
          onClick={() => alElegir(String(minutos))}
        >
          {minutos} min
        </button>
      ))}
    </div>
  )
}
