import { useEffect, useRef, useState } from 'react'
import Icono from '../../shared/Icono.jsx'
import {
  franjaHoraria,
  horaDeMinutos,
  horaEnDoce,
  horaLegible,
  interpretarHora,
  interpretarHoraConPeriodo,
  minutosDelDia,
  ocupaSuFranja,
  periodoDe,
} from './citas.js'

/** La lista ofrece la hora cada cuarto de hora; escrita, cualquier minuto (RB-24). */
const PASO_LISTA = 15

/**
 * La hora de inicio escrita a mano o elegida de una lista (pedido del
 * 2026-12-12). Se escribe en 12 horas con un selector a. m./p. m. al lado
 * (pedido del 2026-12-15); `valor` sigue siendo «HH:MM» de 24 horas.
 *
 * Se escribe como sale («10:30», «1030», «3 pm») y se ordena al salir del
 * campo o con Intro, que no envia el formulario. Lo que no se entiende se
 * queda escrito con su aviso. La lista empieza en la hora puesta (o, hoy y
 * sin hora, en la hora actual) y sigue hacia adelante; es propia y no la del
 * navegador para que sea corta y con desplazamiento. Marca las horas en que la cita, con
 * su duracion, cae sobre otra («ocupado») o sobre una que no se atendio
 * («sin atender»); no las prohibe: el aviso de horario ocupado decide.
 */
/** «16:45» → minutos del dia, para mostrar la sugerencia en a. m./p. m. */
function minutosDeTexto(hhmm) {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}

export default function CampoHora({
  id,
  valor,
  citas = [],
  duracion,
  esHoy = false,
  deshabilitado = false,
  alCambiar,
}) {
  const [abierta, setAbierta] = useState(false)
  const [activa, setActiva] = useState(0)
  const refRaiz = useRef(null)
  const refLista = useRef(null)
  const refBoton = useRef(null)
  const [texto, setTexto] = useState(null)
  // Si la hora cambia desde la linea del dia o los botones, se deja de mostrar lo que se escribia.
  const [valorVisto, setValorVisto] = useState(valor)
  if (valor !== valorVisto) {
    setValorVisto(valor)
    setTexto(null)
  }
  // Sin hora puesta, el selector guarda lo elegido; con hora, sale de ella.
  const [periodoSinHora, setPeriodoSinHora] = useState('am')
  const periodo = periodoDe(valor) ?? periodoSinHora
  const invalido = texto !== null && texto.trim() !== '' && interpretarHora(texto) === null

  function cambiarPeriodo(nuevo) {
    setPeriodoSinHora(nuevo)
    const base = texto !== null ? interpretarHoraConPeriodo(texto, nuevo) : valor
    if (!base) return
    const horas = Number(base.slice(0, 2)) % 12
    alCambiar(`${String(horas + (nuevo === 'pm' ? 12 : 0)).padStart(2, '0')}:${base.slice(3)}`)
    setTexto(null)
  }

  function escribir(evento) {
    const nuevo = evento.target.value
    setTexto(nuevo)
    // «10:30» completo se aplica al momento, para que la linea del dia lo siga,
    // y el campo vuelve a mostrar la hora elegida (la mueven tambien la linea y la lista).
    if (/^\d{1,2}:\d{2}$/.test(nuevo.trim())) {
      const hora = interpretarHoraConPeriodo(nuevo, periodo)
      if (hora) {
        alCambiar(hora)
        setTexto(null)
      }
    }
  }

  function confirmar() {
    if (texto === null) return
    if (texto.trim() === '') {
      alCambiar('')
      setTexto(null)
      return
    }
    const hora = interpretarHoraConPeriodo(texto, periodo)
    if (!hora) return
    alCambiar(hora)
    setTexto(null)
  }

  const delDia = citas.filter((cita) => cita.estado !== 'CANCELADO')
  const { desde, hasta } = franjaHoraria(delDia)
  const minutosCita = Number(duracion) > 0 ? Number(duracion) : PASO_LISTA
  const ahora = new Date()
  const inicioLista =
    valor && interpretarHora(valor)
      ? Number(valor.slice(0, 2)) * 60 + Number(valor.slice(3, 5))
      : esHoy
        ? Math.ceil((ahora.getHours() * 60 + ahora.getMinutes()) / PASO_LISTA) * PASO_LISTA
        : desde * 60
  // La hora puesta va primero aunque no caiga en un cuarto de hora; despues, cada cuarto.
  const minutos = [inicioLista]
  for (let m = Math.floor(inicioLista / PASO_LISTA) * PASO_LISTA + PASO_LISTA; m < hasta * 60; m += PASO_LISTA) {
    minutos.push(m)
  }
  const opciones = minutos
    .filter((minuto) => minuto < 24 * 60)
    .map((minuto) => {
      const encima = delDia.filter(
        (cita) =>
          minutosDelDia(cita.fechaHoraInicio) < minuto + minutosCita && minutosDelDia(cita.fechaHoraFin) > minuto
      )
      const nota = encima.some((cita) => ocupaSuFranja(cita)) ? 'ocupado' : encima.length > 0 ? 'sin atender' : null
      return { valor: horaDeMinutos(minuto), nota }
    })

  useEffect(() => {
    if (!abierta) return undefined
    refLista.current?.focus()
    function alPulsarFuera(evento) {
      if (!refRaiz.current?.contains(evento.target)) setAbierta(false)
    }
    document.addEventListener('pointerdown', alPulsarFuera)
    return () => document.removeEventListener('pointerdown', alPulsarFuera)
  }, [abierta])

  useEffect(() => {
    if (abierta) document.getElementById(`${id}-opcion-${activa}`)?.scrollIntoView?.({ block: 'nearest' })
  }, [abierta, activa, id])

  function abrir() {
    const puesta = opciones.findIndex((opcion) => opcion.valor === valor)
    setActiva(Math.max(puesta, 0))
    setAbierta(true)
  }

  function cerrar(devolverFoco) {
    setAbierta(false)
    if (devolverFoco) refBoton.current?.focus()
  }

  function elegir(indice) {
    const opcion = opciones[indice]
    if (!opcion) return
    setTexto(null)
    alCambiar(opcion.valor)
    cerrar(true)
  }

  function teclaEnLista(evento) {
    const ultimo = opciones.length - 1
    const mover = {
      ArrowDown: Math.min(activa + 1, ultimo),
      ArrowUp: Math.max(activa - 1, 0),
      PageDown: Math.min(activa + 5, ultimo),
      PageUp: Math.max(activa - 5, 0),
      Home: 0,
      End: ultimo,
    }
    if (evento.key in mover) {
      evento.preventDefault()
      setActiva(mover[evento.key])
    } else if (evento.key === 'Enter' || evento.key === ' ') {
      evento.preventDefault()
      elegir(activa)
    } else if (evento.key === 'Escape') {
      evento.preventDefault()
      cerrar(true)
    } else if (evento.key === 'Tab') {
      cerrar(false)
    }
  }

  return (
    <div className="campo-hora" ref={refRaiz}>
      <div className="campo-hora__controles">
        <input
          id={id}
          className="campo__control campo-hora__texto"
          type="text"
          inputMode="numeric"
          autoComplete="off"
          placeholder="H:MM"
          maxLength={10}
          value={texto ?? horaEnDoce(valor)}
          disabled={deshabilitado}
          aria-invalid={invalido || undefined}
          aria-describedby={`${id}-ayuda`}
          onChange={escribir}
          onBlur={confirmar}
          onKeyDown={(evento) => {
            if (evento.key === 'ArrowDown' && evento.altKey) {
              evento.preventDefault()
              abrir()
              return
            }
            if (evento.key !== 'Enter') return
            evento.preventDefault()
            confirmar()
          }}
        />
        <select
          className="selector campo-hora__periodo"
          aria-label="a. m. o p. m."
          value={periodo}
          disabled={deshabilitado}
          onChange={(evento) => cambiarPeriodo(evento.target.value)}
        >
          <option value="am">a. m.</option>
          <option value="pm">p. m.</option>
        </select>
        <button
          ref={refBoton}
          type="button"
          className="boton boton--secundario campo-hora__boton"
          aria-haspopup="listbox"
          aria-expanded={abierta}
          aria-controls={`${id}-lista`}
          disabled={deshabilitado || opciones.length === 0}
          onClick={() => (abierta ? cerrar(false) : abrir())}
        >
          <Icono nombre="reloj" tamano={16} />
          Horas
        </button>
      </div>
      {abierta && (
        <ul
          ref={refLista}
          id={`${id}-lista`}
          className="campo-hora__lista"
          role="listbox"
          tabIndex={-1}
          aria-label="Horas desde la hora puesta"
          aria-activedescendant={`${id}-opcion-${activa}`}
          onKeyDown={teclaEnLista}
        >
          {opciones.map((opcion, indice) => (
            <li
              key={opcion.valor}
              id={`${id}-opcion-${indice}`}
              role="option"
              aria-selected={opcion.valor === valor}
              className={[
                'campo-hora__opcion',
                indice === activa && 'campo-hora__opcion--activa',
                opcion.valor === valor && 'campo-hora__opcion--puesta',
              ]
                .filter(Boolean)
                .join(' ')}
              onPointerEnter={() => setActiva(indice)}
              onClick={() => elegir(indice)}
            >
              <span className="campo-hora__opcion-hora">{horaLegible(minutosDeTexto(opcion.valor))}</span>{' '}
              {opcion.nota && (
                <span className={`campo-hora__nota campo-hora__nota--${opcion.nota === 'ocupado' ? 'ocupado' : 'sin-atender'}`}>{opcion.nota}</span>
              )}
            </li>
          ))}
        </ul>
      )}
      <p className={invalido ? 'campo__error' : 'campo__ayuda'} id={`${id}-ayuda`}>
        {invalido
          ? 'No se entiende esa hora: escríbela como 10:30, 1030 o 3 pm.'
          : 'Escribe la hora (10:30, 1030) y elige a. m. o p. m.'}
      </p>
    </div>
  )
}
