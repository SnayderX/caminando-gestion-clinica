import { useId, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useConfirmacion } from '../../shared/useConfirmacion.jsx'
import { correrCitas } from './api.js'
import { localAIso, nombreEspecialista } from './citas.js'
import { describirError } from './errores.js'

/**
 * Mover citas desde la Agenda (reunion con el cliente del 2026-10-08,
 * ADR-124). Cada movimiento queda en el historial de la cita, con motivo
 * si se escribe (opcional desde el 2026-12-14); el backend vuelve a validar solapamiento, sede y dia (ADR-084,
 * RB-35).
 */

/**
 * Correr un bloque: las citas Disponibles y Pendientes de un especialista en
 * la sede, desde una hora hasta el final del dia, X minutos mas tarde o mas
 * temprano. Todas o ninguna: si alguna chocaria, el backend dice cuales.
 */
export function PanelCorrerCitas({ especialistas, idEspecialistaInicial, idSede, fecha, token, alTerminar, alCancelar }) {
  const idCampo = useId()
  const [idEspecialista, setIdEspecialista] = useState(
    String(idEspecialistaInicial ?? especialistas[0]?.id ?? '')
  )
  const [desde, setDesde] = useState('')
  const [sentido, setSentido] = useState('tarde')
  const [minutos, setMinutos] = useState('')
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState(null)
  const [dialogo, confirmar] = useConfirmacion()
  const [enviando, setEnviando] = useState(false)

  async function alEnviar(evento) {
    evento.preventDefault()
    const cantidad = Number(minutos)
    if (!idEspecialista || !desde || !Number.isInteger(cantidad) || cantidad <= 0) {
      setError({
        mensaje: 'Completa el especialista, la hora y los minutos (un número entero mayor que cero).',
        detalles: [],
      })
      return
    }
    await correr(cantidad, false)
  }

  async function correr(cantidad, permitirCruce) {
    setError(null)
    setEnviando(true)
    try {
      const movidas = await correrCitas(
        {
          idSede: Number(idSede),
          idEspecialista: Number(idEspecialista),
          desde: localAIso(`${fecha}T${desde}`),
          minutos: sentido === 'tarde' ? cantidad : -cantidad,
          motivo: motivo.trim() || null,
          permitirCruce,
        },
        token
      )
      const especialista = especialistas.find((uno) => String(uno.id) === idEspecialista)
      const nombre = especialista ? nombreEspecialista(especialista) : 'el especialista'
      alTerminar(
        movidas.length === 0
          ? `${nombre} no tenía citas pendientes ni libres desde las ${desde}: no se movió nada.`
          : `Se ${movidas.length === 1 ? 'corrió 1 cita' : `corrieron ${movidas.length} citas`} de ${nombre} ${cantidad} min ${sentido === 'tarde' ? 'más tarde' : 'más temprano'}.`
      )
    } catch (causa) {
      setEnviando(false)
      // El backend dice que citas chocarian: en el centro, y se corren igual
      // solo si lo confirman (pedido de la clinica del 2026-12-15).
      if (causa?.codigo === 'citas_del_bloque_superpuestas' && !permitirCruce) {
        const seguir = await confirmar({
          titulo: 'Algunas citas se cruzarían',
          mensaje: `${causa.message} ¿Correrlas igual? En la agenda se verán en rojo.`,
          accion: 'Correr igual',
          textoVolver: 'Volver',
          peligro: true,
        })
        if (seguir) await correr(cantidad, true)
        return
      }
      setError(describirError(causa))
    }
  }

  return (
    <form className="tarjeta citas__formulario citas__mover" onSubmit={alEnviar} noValidate>
      <div className="citas__panel-titulo">
        <Icono nombre="reprogramar" tamano={18} />
        <h2 className="tarjeta__titulo">Correr citas</h2>
      </div>
      <p className="tarjeta__descripcion">
        Mueve todas las citas pendientes y libres del especialista desde esa hora hasta el final del día. Si alguna
        chocara con otra cita, se pide confirmar antes de moverlas.
      </p>
      {error && <Alerta titulo="No se pudieron correr" {...error} />}
      <div className="citas__campos">
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-especialista`}>
            Especialista
          </label>
          <select
            id={`${idCampo}-especialista`}
            className="campo__control"
            value={idEspecialista}
            disabled={enviando}
            onChange={(evento) => setIdEspecialista(evento.target.value)}
          >
            {especialistas.map((uno) => (
              <option key={uno.id} value={uno.id}>
                {nombreEspecialista(uno)}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-desde`}>
            Desde las
          </label>
          <input
            id={`${idCampo}-desde`}
            className="campo__control"
            type="time"
            value={desde}
            disabled={enviando}
            onChange={(evento) => setDesde(evento.target.value)}
          />
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-minutos`}>
            Minutos
          </label>
          <input
            id={`${idCampo}-minutos`}
            className="campo__control"
            type="number"
            min="1"
            step="1"
            value={minutos}
            disabled={enviando}
            onChange={(evento) => setMinutos(evento.target.value)}
          />
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-sentido`}>
            Hacia
          </label>
          <select
            id={`${idCampo}-sentido`}
            className="campo__control"
            value={sentido}
            disabled={enviando}
            onChange={(evento) => setSentido(evento.target.value)}
          >
            <option value="tarde">Más tarde</option>
            <option value="temprano">Más temprano</option>
          </select>
        </div>
      </div>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
          Motivo del cambio (opcional)
        </label>
        <textarea
          id={`${idCampo}-motivo`}
          className="campo__control"
          rows={2}
          maxLength={2000}
          value={motivo}
          disabled={enviando}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
      </div>
      <div className="citas__pie-formulario">
        <button type="button" className="boton boton--secundario" onClick={alCancelar} disabled={enviando}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Corriendo…' : 'Correr citas'}
        </button>
      </div>
      {dialogo}
    </form>
  )
}
