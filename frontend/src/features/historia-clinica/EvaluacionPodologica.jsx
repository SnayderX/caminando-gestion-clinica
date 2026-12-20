import { useId, useState } from 'react'
import Alerta from '../../shared/Alerta.jsx'
import { nombreEspecialista } from '../citas/citas.js'
import { guardarEvaluacionPodologica } from './api.js'
import { describirError } from './errores.js'
import {
  alternarCodigo,
  datosDesdeEvaluacion,
  etiquetaDe,
  evaluacionParaApi,
  formatearDia,
} from './historia.js'

const PIES = [
  { clave: 'derecho', titulo: 'Pie derecho' },
  { clave: 'izquierdo', titulo: 'Pie izquierdo' },
]

/**
 * Ficha de evaluacion inicial podologica (Fase 2, ADR-097; RF-24): una por
 * historia, la abre el Especialista y se edita sobre la misma ficha. Solo el
 * Especialista la guarda; el resto la ve.
 *
 * @param {object} catalogo listas fijas de `obtenerCatalogoHistoria`; nulo mientras carga
 */
export default function EvaluacionPodologica({
  idPaciente,
  evaluacion,
  catalogo,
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
    setDatos(datosDesdeEvaluacion(evaluacion))
    setError(null)
    setEditando(true)
  }

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
  }

  function cambiarPie(pie, clave, valor) {
    setDatos((previos) => ({ ...previos, [pie]: { ...previos[pie], [clave]: valor } }))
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
      const guardada = await guardarEvaluacionPodologica(idPaciente, evaluacionParaApi(datos), token)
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
        <h2 className="tarjeta__titulo">Evaluación inicial</h2>
        {puedeEditar && !editando && (
          <button
            type="button"
            className="boton boton--secundario"
            disabled={!catalogo}
            onClick={empezarAEditar}
          >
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
              <label className="campo__etiqueta" htmlFor={`${idCampo}-riesgo`}>
                Riesgo de pie diabético
              </label>
              <select
                id={`${idCampo}-riesgo`}
                className="campo__control"
                value={datos.riesgoPieDiabetico}
                disabled={enviando}
                onChange={(evento) => cambiar('riesgoPieDiabetico', evento.target.value)}
              >
                {catalogo.riesgosPieDiabetico.map((item) => (
                  <option key={item.codigo} value={item.codigo}>
                    {item.nombre}
                  </option>
                ))}
              </select>
            </div>
            <CampoTexto
              id={`${idCampo}-motivo`}
              etiqueta="Motivo de consulta"
              valor={datos.motivoConsulta}
              ancho
              multilinea
              disabled={enviando}
              alCambiar={(valor) => cambiar('motivoConsulta', valor)}
            />
            <CampoTexto
              id={`${idCampo}-calzado`}
              etiqueta="Calzado habitual"
              valor={datos.calzadoHabitual}
              disabled={enviando}
              alCambiar={(valor) => cambiar('calzadoHabitual', valor)}
            />
            <CampoTexto
              id={`${idCampo}-actividad`}
              etiqueta="Actividad física u ocupación"
              valor={datos.actividad}
              disabled={enviando}
              alCambiar={(valor) => cambiar('actividad', valor)}
            />
          </div>

          <div className="historia__pies">
            {PIES.map((pie) => (
              <div key={pie.clave} className="historia__pie">
                <p className="historia__pie-titulo">{pie.titulo}</p>
                <CampoSelector
                  id={`${idCampo}-${pie.clave}-tipo`}
                  etiqueta="Tipo de pie"
                  valor={datos[pie.clave].tipoPie}
                  opciones={catalogo.tiposDePie}
                  disabled={enviando}
                  alCambiar={(valor) => cambiarPie(pie.clave, 'tipoPie', valor)}
                />
                <fieldset className="campo">
                  <legend className="campo__etiqueta">Alteraciones</legend>
                  <div className="casillas">
                    {catalogo.alteraciones.map((alteracion) => (
                      <label key={alteracion.codigo} className="casilla">
                        <input
                          type="checkbox"
                          checked={datos[pie.clave].alteraciones.includes(alteracion.codigo)}
                          disabled={enviando}
                          onChange={() =>
                            cambiarPie(
                              pie.clave,
                              'alteraciones',
                              alternarCodigo(datos[pie.clave].alteraciones, alteracion.codigo)
                            )
                          }
                        />
                        {alteracion.nombre}
                      </label>
                    ))}
                  </div>
                </fieldset>
                <CampoTexto
                  id={`${idCampo}-${pie.clave}-otra`}
                  etiqueta="Otra alteración"
                  valor={datos[pie.clave].alteracionOtra}
                  disabled={enviando}
                  alCambiar={(valor) => cambiarPie(pie.clave, 'alteracionOtra', valor)}
                />
                <CampoSelector
                  id={`${idCampo}-${pie.clave}-pulsos`}
                  etiqueta="Pulsos pedios"
                  valor={datos[pie.clave].pulsos}
                  opciones={catalogo.estadosPulsos}
                  disabled={enviando}
                  alCambiar={(valor) => cambiarPie(pie.clave, 'pulsos', valor)}
                />
                <CampoSelector
                  id={`${idCampo}-${pie.clave}-sensibilidad`}
                  etiqueta="Sensibilidad (monofilamento)"
                  valor={datos[pie.clave].sensibilidad}
                  opciones={catalogo.sensibilidades}
                  disabled={enviando}
                  alCambiar={(valor) => cambiarPie(pie.clave, 'sensibilidad', valor)}
                />
              </div>
            ))}
          </div>

          <div className="historia__campos">
            <CampoTexto
              id={`${idCampo}-piel`}
              etiqueta="Estado de piel y uñas"
              valor={datos.pielUnas}
              multilinea
              disabled={enviando}
              alCambiar={(valor) => cambiar('pielUnas', valor)}
            />
            <CampoTexto
              id={`${idCampo}-marcha`}
              etiqueta="Marcha"
              valor={datos.marcha}
              multilinea
              disabled={enviando}
              alCambiar={(valor) => cambiar('marcha', valor)}
            />
            <CampoTexto
              id={`${idCampo}-diagnostico`}
              etiqueta="Diagnóstico inicial"
              valor={datos.diagnosticoInicial}
              ancho
              multilinea
              disabled={enviando}
              alCambiar={(valor) => cambiar('diagnosticoInicial', valor)}
            />
            <CampoTexto
              id={`${idCampo}-plan`}
              etiqueta="Plan inicial"
              valor={datos.planInicial}
              ancho
              multilinea
              disabled={enviando}
              alCambiar={(valor) => cambiar('planInicial', valor)}
            />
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
        <VistaEvaluacion evaluacion={evaluacion} catalogo={catalogo} />
      )}
    </section>
  )
}

function VistaEvaluacion({ evaluacion, catalogo }) {
  if (!evaluacion) {
    return (
      <p className="historia__vacio">
        Todavía no se registró la evaluación inicial. La abre el especialista en la
        primera consulta.
      </p>
    )
  }

  const generales = [
    ['Motivo de consulta', evaluacion.motivoConsulta],
    ['Calzado habitual', evaluacion.calzadoHabitual],
    ['Actividad física u ocupación', evaluacion.actividad],
    ['Riesgo de pie diabético', etiquetaDe(catalogo?.riesgosPieDiabetico, evaluacion.riesgoPieDiabetico)],
    ['Estado de piel y uñas', evaluacion.pielUnas],
    ['Marcha', evaluacion.marcha],
    ['Diagnóstico inicial', evaluacion.diagnosticoInicial],
    ['Plan inicial', evaluacion.planInicial],
  ].filter(([, valor]) => valor)

  return (
    <>
      <p className="historia__meta">
        {formatearDia(evaluacion.fecha)} · {nombreEspecialista(evaluacion.especialista)}
      </p>
      <dl className="historia__datos">
        {generales.map(([etiqueta, valor]) => (
          <div key={etiqueta}>
            <dt>{etiqueta}</dt>
            <dd>{valor}</dd>
          </div>
        ))}
      </dl>
      <div className="historia__pies">
        {PIES.map((pie) => {
          const datosPie = evaluacion[pie.clave]
          const alteraciones = [
            ...datosPie.alteraciones.map((codigo) => etiquetaDe(catalogo?.alteraciones, codigo)),
            ...(datosPie.alteracionOtra ? [datosPie.alteracionOtra] : []),
          ]
          return (
            <div key={pie.clave} className="historia__pie">
              <p className="historia__pie-titulo">{pie.titulo}</p>
              <dl className="lista-datos">
                <div>
                  <dt>Tipo de pie</dt>
                  <dd>{datosPie.tipoPie ? etiquetaDe(catalogo?.tiposDePie, datosPie.tipoPie) : '—'}</dd>
                </div>
                <div>
                  <dt>Alteraciones</dt>
                  <dd>{alteraciones.length > 0 ? alteraciones.join(', ') : '—'}</dd>
                </div>
                <div>
                  <dt>Pulsos pedios</dt>
                  <dd>{datosPie.pulsos ? etiquetaDe(catalogo?.estadosPulsos, datosPie.pulsos) : '—'}</dd>
                </div>
                <div>
                  <dt>Sensibilidad</dt>
                  <dd>
                    {datosPie.sensibilidad
                      ? etiquetaDe(catalogo?.sensibilidades, datosPie.sensibilidad)
                      : '—'}
                  </dd>
                </div>
              </dl>
            </div>
          )
        })}
      </div>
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

function CampoSelector({ id, etiqueta, valor, opciones, alCambiar, disabled }) {
  return (
    <div className="campo">
      <label className="campo__etiqueta" htmlFor={id}>
        {etiqueta}
      </label>
      <select
        id={id}
        className="campo__control"
        value={valor}
        disabled={disabled}
        onChange={(evento) => alCambiar(evento.target.value)}
      >
        <option value="">Sin registrar</option>
        {opciones.map((opcion) => (
          <option key={opcion.codigo} value={opcion.codigo}>
            {opcion.nombre}
          </option>
        ))}
      </select>
    </div>
  )
}
