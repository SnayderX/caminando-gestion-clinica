import { useId, useState } from 'react'
import { describirErrorApi } from '../../lib/erroresApi.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import { puedeCobrar } from '../auth/roles.js'
import { formatearFechaHora, hoyLocal } from '../citas/citas.js'
import { fechaCorta } from '../paquetes/datosPaquete.js'
import '../paquetes/paquetes.css'
import { crearRecordatorio, listarRecordatorios, marcarRecordatorioHecho } from './api.js'

const MENSAJES = {
  recordatorio_no_encontrado: 'Este recordatorio ya no existe.',
  recordatorio_ya_hecho: 'Alguien ya lo marcó como hecho.',
}
const describirError = (error) => describirErrorApi(error, MENSAJES)

/**
 * Recordatorios del paciente en su ficha (reunion del 2026-10-08, ADR-125):
 * notas con fecha que, desde ese dia, salen en los Avisos de la Agenda de
 * sus sedes hasta que alguien las marca hechas.
 */
export default function RecordatoriosDelPaciente({ idPaciente, usuario, token }) {
  const idCampo = useId()
  const gestiona = puedeCobrar(usuario)
  const [fecha, setFecha] = useState(hoyLocal)
  const [texto, setTexto] = useState('')
  const [error, setError] = useState(null)
  const [ocupado, setOcupado] = useState(false)
  const consulta = useConsulta(
    (senal) => listarRecordatorios(idPaciente, token, senal),
    [idPaciente, token],
    { traducir: describirError }
  )
  const recordatorios = consulta.datos ?? []

  async function ejecutar(accion, alTerminar) {
    setError(null)
    setOcupado(true)
    try {
      alTerminar(await accion())
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(false)
    }
  }

  function alEnviar(evento) {
    evento.preventDefault()
    if (!fecha || !texto.trim()) {
      setError({ mensaje: 'Indica la fecha y el texto del recordatorio.', detalles: [] })
      return
    }
    ejecutar(
      () => crearRecordatorio(idPaciente, { fecha, texto: texto.trim() }, token),
      (creado) => {
        consulta.actualizar((previos) =>
          [creado, ...previos].sort((a, b) => b.fecha.localeCompare(a.fecha) || b.id - a.id)
        )
        setTexto('')
      }
    )
  }

  return (
    <section className="tarjeta paquetes__del-paciente" aria-labelledby={`recordatorios-${idPaciente}`}>
      <h2 className="tarjeta__titulo" id={`recordatorios-${idPaciente}`}>
        Recordatorios
      </h2>
      <p className="tarjeta__descripcion">
        Desde su fecha salen en los Avisos de la Agenda hasta que alguien los marca como hechos.
      </p>
      {error && <Alerta titulo="No se pudo completar" {...error} />}
      {consulta.error && <Alerta titulo="No se pudieron cargar los recordatorios" {...consulta.error} />}

      {gestiona && (
        <form className="paquetes__accion" onSubmit={alEnviar} noValidate>
          <div className="paquetes__campos">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-fecha`}>
                Fecha
              </label>
              <input
                id={`${idCampo}-fecha`}
                className="campo__control"
                type="date"
                value={fecha}
                disabled={ocupado}
                onChange={(evento) => setFecha(evento.target.value)}
              />
            </div>
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-texto`}>
                Recordatorio
              </label>
              <input
                id={`${idCampo}-texto`}
                className="campo__control"
                maxLength={2000}
                value={texto}
                disabled={ocupado}
                onChange={(evento) => setTexto(evento.target.value)}
              />
            </div>
          </div>
          <div className="paquetes__pie">
            <button type="submit" className="boton" disabled={ocupado}>
              Añadir recordatorio
            </button>
          </div>
        </form>
      )}

      {!consulta.cargando && !consulta.error && recordatorios.length === 0 && (
        <p className="campo__ayuda">Sin recordatorios.</p>
      )}
      {recordatorios.length > 0 && (
        <ul className="citas__historial">
          {recordatorios.map((nota) => (
            <li key={nota.id} className="citas__historial-cambio">
              <p className="citas__historial-que">
                <strong>{fechaCorta(nota.fecha)}</strong> · {nota.texto}
              </p>
              <p className="campo__ayuda">
                {nota.creadoPor}
                {nota.hechoEn
                  ? ` · hecho por ${nota.hechoPor} el ${formatearFechaHora(nota.hechoEn)}`
                  : ' · pendiente'}
              </p>
              {gestiona && !nota.hechoEn && (
                <button
                  type="button"
                  className="boton boton--fantasma"
                  disabled={ocupado}
                  onClick={() =>
                    ejecutar(
                      () => marcarRecordatorioHecho(nota.id, token),
                      (hecho) =>
                        consulta.actualizar((previos) => previos.map((uno) => (uno.id === hecho.id ? hecho : uno)))
                    )
                  }
                >
                  Marcar como hecho
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
