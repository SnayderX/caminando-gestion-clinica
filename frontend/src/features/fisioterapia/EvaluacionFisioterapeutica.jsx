import { useId, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import { nombreEspecialista } from '../citas/citas.js'
import { formatearDia } from '../historia-clinica/historia.js'
import { guardarEvaluacionFisioterapeutica } from './api.js'
import { describirError } from './errores.js'
import {
  datosDesdeEvaluacionFisioterapeutica,
  evaluacionFisioterapeuticaParaApi,
} from './fisioterapia.js'

const CAMPOS_TEXTO = [
  { clave: 'motivo', etiqueta: 'Motivo', ancho: true, multilinea: true },
  { clave: 'zonaAfectada', etiqueta: 'Zona o segmento afectado' },
  { clave: 'inicioEvolucion', etiqueta: 'Inicio y evolución del cuadro', ancho: true, multilinea: true },
  { clave: 'rangoMovimiento', etiqueta: 'Rango de movimiento (por articulación)', multilinea: true },
  { clave: 'fuerzaMuscular', etiqueta: 'Fuerza muscular (escala 0-5)', multilinea: true },
  { clave: 'pruebasFuncionales', etiqueta: 'Pruebas funcionales', ancho: true, multilinea: true },
  { clave: 'objetivo', etiqueta: 'Objetivo del tratamiento', ancho: true, multilinea: true },
]

/**
 * Ficha de evaluacion fisioterapeutica inicial (Fase 2, ADR-097; RF-25): una
 * por historia, la abre el especialista de Fisioterapia y se edita sobre la
 * misma ficha. El resto la ve. "Sesiones previstas" se propone al abrir el
 * plan de tratamiento.
 */
export default function EvaluacionFisioterapeutica({
  idPaciente,
  evaluacion,
  token,
  puedeEditar,
  alGuardar,
}) {
  const [editando, setEditando] = useState(false)
  const [datos, setDatos] = useState(null)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idCampo = useId()

  function empezarAEditar() {
    setDatos(datosDesdeEvaluacionFisioterapeutica(evaluacion))
    setError(null)
    setEditando(true)
  }

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    if (!datos.fecha) {
      setError({ mensaje: 'Indica la fecha de la evaluación.', detalles: [] })
      return
    }
    setError(null)
    setEnviando(true)
    try {
      const guardada = await guardarEvaluacionFisioterapeutica(
        idPaciente,
        evaluacionFisioterapeuticaParaApi(datos),
        token
      )
      alGuardar(guardada)
      setEditando(false)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <section className="tarjeta">
      <div className="historia__tarjeta-cabecera">
        <h2 className="tarjeta__titulo">Evaluación fisioterapéutica</h2>
        {puedeEditar && !editando && (
          <button type="button" className="boton boton--secundario" onClick={empezarAEditar}>
            {evaluacion ? 'Editar' : 'Registrar evaluación'}
          </button>
        )}
      </div>

      {editando ? (
        <form className="historia__formulario" onSubmit={alEnviar} noValidate>
          {error && <Alerta titulo="No se pudo guardar" {...error} />}

          <div className="historia__campos">
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-fecha`}>
                Fecha de la evaluación
              </label>
              <input
                id={`${idCampo}-fecha`}
                className="campo__control"
                type="date"
                value={datos.fecha}
                disabled={enviando}
                onChange={(evento) => cambiar('fecha', evento.target.value)}
              />
            </div>
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-dolor`}>
                Dolor (0 a 10)
              </label>
              <input
                id={`${idCampo}-dolor`}
                className="campo__control"
                type="number"
                min={0}
                max={10}
                value={datos.dolor}
                disabled={enviando}
                onChange={(evento) => cambiar('dolor', evento.target.value)}
              />
            </div>
            <div className="campo">
              <label className="campo__etiqueta" htmlFor={`${idCampo}-sesiones`}>
                Sesiones previstas
              </label>
              <input
                id={`${idCampo}-sesiones`}
                className="campo__control"
                type="number"
                min={1}
                value={datos.sesionesPrevistas}
                disabled={enviando}
                onChange={(evento) => cambiar('sesionesPrevistas', evento.target.value)}
              />
              <p className="campo__ayuda">Se proponen al abrir el plan de tratamiento.</p>
            </div>
            {CAMPOS_TEXTO.map((campo) => (
              <CampoTexto
                key={campo.clave}
                id={`${idCampo}-${campo.clave}`}
                etiqueta={campo.etiqueta}
                valor={datos[campo.clave]}
                ancho={campo.ancho}
                multilinea={campo.multilinea}
                disabled={enviando}
                alCambiar={(valor) => cambiar(campo.clave, valor)}
              />
            ))}
          </div>

          <div className="historia__acciones">
            <button
              type="button"
              className="boton boton--secundario"
              disabled={enviando}
              onClick={() => setEditando(false)}
            >
              Cancelar
            </button>
            <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
              {enviando ? 'Guardando…' : 'Guardar evaluación'}
            </button>
          </div>
        </form>
      ) : (
        <VistaEvaluacion evaluacion={evaluacion} />
      )}
    </section>
  )
}

function VistaEvaluacion({ evaluacion }) {
  if (!evaluacion) {
    return (
      <p className="historia__vacio">
        Todavía no se registró la evaluación fisioterapéutica. La abre el especialista de
        Fisioterapia en la primera sesión.
      </p>
    )
  }

  const datos = [
    ['Dolor', evaluacion.dolor == null ? null : `${evaluacion.dolor} / 10`],
    ['Sesiones previstas', evaluacion.sesionesPrevistas],
    ...CAMPOS_TEXTO.map((campo) => [campo.etiqueta, evaluacion[campo.clave]]),
  ].filter(([, valor]) => valor != null && valor !== '')

  return (
    <>
      <p className="historia__meta">
        {formatearDia(evaluacion.fecha)} · {nombreEspecialista(evaluacion.especialista)}
      </p>
      <dl className="historia__datos">
        {datos.map(([etiqueta, valor]) => (
          <div key={etiqueta}>
            <dt>{etiqueta}</dt>
            <dd>{valor}</dd>
          </div>
        ))}
      </dl>
    </>
  )
}

function CampoTexto({ id, etiqueta, valor, alCambiar, disabled, ancho = false, multilinea = false }) {
  const Control = multilinea ? 'textarea' : 'input'
  return (
    <div className={`campo ${ancho ? 'historia__campo--ancho' : ''}`}>
      <label className="campo__etiqueta" htmlFor={id}>
        {etiqueta}
      </label>
      <Control
        id={id}
        className="campo__control"
        type={multilinea ? undefined : 'text'}
        maxLength={multilinea ? 2000 : 200}
        value={valor}
        disabled={disabled}
        onChange={(evento) => alCambiar(evento.target.value)}
      />
    </div>
  )
}
