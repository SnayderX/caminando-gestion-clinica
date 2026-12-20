import { useId, useState } from 'react'
import { Link } from 'react-router-dom'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { formatearFechaHora, nombreEspecialista } from '../citas/citas.js'
import { formatearDia } from '../historia-clinica/historia.js'
import CurvaDolor from './CurvaDolor.jsx'
import { abrirPlan, cerrarPlan, editarPlan } from './api.js'
import { describirError } from './errores.js'
import {
  avanceEnDecenas,
  claseDeEstadoPlan,
  datosDesdePlan,
  etiquetaDeEstadoPlan,
  planActivoDe,
  planNuevoDesde,
  planParaApi,
  planesCerradosDe,
} from './fisioterapia.js'
import './fisioterapia.css'

const MODO_ABRIR = 'abrir'
const MODO_EDITAR = 'editar'
const MODO_CERRAR = 'cerrar'

/**
 * Plan de tratamiento de Fisioterapia en la ficha del paciente (Fase 2,
 * ADR-097; RF-25, CU-19): el plan activo con sus sesiones y la curva de
 * dolor, los botones de abrir, editar y cerrar para el fisioterapeuta, y los
 * planes anteriores plegados. Las sesiones se registran desde la cita, no
 * desde aqui.
 *
 * @param {object} planes respuesta de `listarPlanes` (`{planes, puedeGestionar}`)
 * @param {object} evaluacion la evaluacion fisioterapeutica, para proponer objetivo y sesiones
 * @param {(planes: object) => void} alCambiar recibe la respuesta ya actualizada
 */
export default function PlanTratamiento({
  idPaciente,
  planes,
  cargando = false,
  evaluacion,
  token,
  alCambiar,
}) {
  const [modo, setModo] = useState(null)
  const [datos, setDatos] = useState(null)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  const lista = planes?.planes ?? []
  const puedeGestionar = planes?.puedeGestionar ?? false
  const activo = planActivoDe(lista)
  const cerrados = planesCerradosDe(lista)

  function empezar(nuevoModo) {
    setError(null)
    if (nuevoModo === MODO_ABRIR) setDatos(planNuevoDesde(evaluacion))
    if (nuevoModo === MODO_EDITAR) setDatos(datosDesdePlan(activo))
    if (nuevoModo === MODO_CERRAR) setDatos({ estado: 'COMPLETADO', motivo: '' })
    setModo(nuevoModo)
  }

  function cancelar() {
    setModo(null)
    setDatos(null)
  }

  // Cada operacion devuelve el plan ya actualizado: se pisa en la lista en
  // memoria en vez de volver a pedirla.
  async function ejecutar(accion, integrar) {
    setError(null)
    setEnviando(true)
    try {
      const plan = await accion()
      alCambiar({ ...planes, planes: integrar(plan) })
      cancelar()
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  function guardar(valores) {
    if (modo === MODO_ABRIR) {
      ejecutar(
        () => abrirPlan(idPaciente, planParaApi(valores), token),
        (plan) => [plan, ...lista]
      )
    } else {
      ejecutar(
        () => editarPlan(idPaciente, activo.id, planParaApi(valores), token),
        (plan) => lista.map((actual) => (actual.id === plan.id ? plan : actual))
      )
    }
  }

  function cerrar(valores) {
    ejecutar(
      () =>
        cerrarPlan(
          idPaciente,
          activo.id,
          { estado: valores.estado, motivo: valores.motivo.trim() || null },
          token
        ),
      (plan) => lista.map((actual) => (actual.id === plan.id ? plan : actual))
    )
  }

  return (
    <section className="tarjeta">
      <div className="historia__tarjeta-cabecera">
        <h2 className="tarjeta__titulo">Plan de tratamiento</h2>
        {puedeGestionar && !cargando && !modo && !activo && (
          <button type="button" className="boton boton--secundario" onClick={() => empezar(MODO_ABRIR)}>
            <Icono nombre="mas" tamano={16} />
            Abrir plan
          </button>
        )}
        {puedeGestionar && !modo && activo && (
          <div className="pagina__acciones">
            <button type="button" className="boton boton--secundario" onClick={() => empezar(MODO_EDITAR)}>
              Editar
            </button>
            <button type="button" className="boton boton--secundario" onClick={() => empezar(MODO_CERRAR)}>
              Cerrar plan
            </button>
          </div>
        )}
      </div>

      {error && <Alerta titulo="No se pudo completar" {...error} />}

      {(modo === MODO_ABRIR || modo === MODO_EDITAR) && (
        <FormularioPlan
          inicial={datos}
          titulo={modo === MODO_ABRIR ? 'Nuevo plan' : 'Editar plan'}
          textoEnviar={modo === MODO_ABRIR ? 'Abrir plan' : 'Guardar cambios'}
          enviando={enviando}
          onEnviar={guardar}
          onCancelar={cancelar}
        />
      )}
      {modo === MODO_CERRAR && (
        <FormularioCierre inicial={datos} enviando={enviando} onEnviar={cerrar} onCancelar={cancelar} />
      )}

      {cargando && <p className="historia__vacio">Cargando el plan de tratamiento…</p>}
      {!cargando && !modo && !activo && (
        <p className="historia__vacio">
          {cerrados.length === 0
            ? 'Todavía no hay un plan de tratamiento. Lo abre el especialista de Fisioterapia.'
            : 'No hay un plan activo.'}
        </p>
      )}
      {activo && <DetallePlan plan={activo} />}

      {cerrados.length > 0 && (
        <div className="fisioterapia__anteriores">
          <p className="fisioterapia__subtitulo">Planes anteriores</p>
          {cerrados.map((plan) => (
            <details key={plan.id} className="fisioterapia__anterior">
              <summary>
                <span className={`etiqueta ${claseDeEstadoPlan(plan.estado)}`}>
                  {etiquetaDeEstadoPlan(plan.estado)}
                </span>
                {formatearDia(plan.fechaInicio)} · {plan.sesionesRealizadas} de {plan.sesionesPrevistas}{' '}
                sesiones
              </summary>
              <div className="fisioterapia__anterior-cuerpo">
                <DetallePlan plan={plan} />
              </div>
            </details>
          ))}
        </div>
      )}
    </section>
  )
}

function DetallePlan({ plan }) {
  const avance = avanceEnDecenas(plan)
  return (
    <>
      <p className="historia__meta">
        <span className={`etiqueta ${claseDeEstadoPlan(plan.estado)}`}>
          {etiquetaDeEstadoPlan(plan.estado)}
        </span>{' '}
        · Desde {formatearDia(plan.fechaInicio)} · {nombreEspecialista(plan.especialista)}
      </p>
      {plan.objetivo && (
        <dl className="historia__datos">
          <div>
            <dt>Objetivo</dt>
            <dd>{plan.objetivo}</dd>
          </div>
        </dl>
      )}
      <div className="fisioterapia__progreso">
        <span className="fisioterapia__progreso-cifra">
          {plan.sesionesRealizadas} / {plan.sesionesPrevistas}
        </span>
        <span className="fisioterapia__progreso-texto">sesiones realizadas</span>
      </div>
      <div className="fisioterapia__barra" aria-hidden="true">
        <div className="fisioterapia__barra-relleno" data-avance={avance} />
      </div>
      {plan.estado !== 'ACTIVO' && (
        <p className="fisioterapia__cierre">
          {etiquetaDeEstadoPlan(plan.estado)} el {formatearFechaHora(plan.cerradoEn)}
          {plan.cerradoPor ? ` por ${plan.cerradoPor}` : ''}
          {plan.motivoCierre ? `. Motivo: ${plan.motivoCierre}` : ''}.
        </p>
      )}

      <div className="fisioterapia__bloques">
        <div>
          <p className="fisioterapia__subtitulo">Sesiones</p>
          {plan.sesiones.length === 0 ? (
            <p className="fisioterapia__curva-vacia">
              Ninguna todavía. Se registran al atender la cita de Fisioterapia.
            </p>
          ) : (
            <ol className="fisioterapia__sesiones">
              {plan.sesiones.map((sesion) => (
                <li key={sesion.id} className="fisioterapia__sesion">
                  <span className="fisioterapia__sesion-numero">S{sesion.numero}</span>
                  <div className="fisioterapia__sesion-cuerpo">
                    <p className="fisioterapia__sesion-meta">
                      <Link to={`/citas/${sesion.idCita}`}>{formatearFechaHora(sesion.fechaCita)}</Link>
                      {' · '}
                      {nombreEspecialista(sesion.especialista)}
                      {sesion.dolor != null ? ` · dolor ${sesion.dolor} / 10` : ''}
                    </p>
                    {sesion.evolucion && (
                      <p className="fisioterapia__sesion-evolucion">{sesion.evolucion}</p>
                    )}
                  </div>
                </li>
              ))}
            </ol>
          )}
        </div>
        <div>
          <p className="fisioterapia__subtitulo">Curva de dolor</p>
          <CurvaDolor sesiones={plan.sesiones} />
        </div>
      </div>
    </>
  )
}

function FormularioPlan({ inicial, titulo, textoEnviar, enviando, onEnviar, onCancelar }) {
  const [datos, setDatos] = useState(inicial)
  const [aviso, setAviso] = useState(null)
  const idCampo = useId()

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
  }

  function alEnviar(evento) {
    evento.preventDefault()
    if (!datos.fechaInicio || datos.sesionesPrevistas === '' || Number(datos.sesionesPrevistas) < 1) {
      setAviso({ mensaje: 'Indica la fecha de inicio y al menos una sesión prevista.', detalles: [] })
      return
    }
    setAviso(null)
    onEnviar(datos)
  }

  return (
    <form className="historia__formulario" onSubmit={alEnviar} noValidate>
      <p className="fisioterapia__subtitulo">{titulo}</p>
      {aviso && <Alerta titulo="Faltan datos" {...aviso} />}
      <div className="historia__campos">
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-inicio`}>
            Fecha de inicio
          </label>
          <input
            id={`${idCampo}-inicio`}
            className="campo__control"
            type="date"
            value={datos.fechaInicio}
            disabled={enviando}
            onChange={(evento) => cambiar('fechaInicio', evento.target.value)}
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
          <p className="campo__ayuda">Al alcanzarlas, el plan queda completado.</p>
        </div>
        <div className="campo historia__campo--ancho">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-objetivo`}>
            Objetivo
          </label>
          <textarea
            id={`${idCampo}-objetivo`}
            className="campo__control"
            maxLength={2000}
            value={datos.objetivo}
            disabled={enviando}
            onChange={(evento) => cambiar('objetivo', evento.target.value)}
          />
        </div>
      </div>
      <div className="historia__acciones">
        <button type="button" className="boton boton--secundario" disabled={enviando} onClick={onCancelar}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Guardando…' : textoEnviar}
        </button>
      </div>
    </form>
  )
}

function FormularioCierre({ inicial, enviando, onEnviar, onCancelar }) {
  const [datos, setDatos] = useState(inicial)
  const [aviso, setAviso] = useState(null)
  const idCampo = useId()
  const abandona = datos.estado === 'ABANDONADO'

  function alEnviar(evento) {
    evento.preventDefault()
    if (abandona && datos.motivo.trim() === '') {
      setAviso({ mensaje: 'Abandonar un plan exige indicar el motivo.', detalles: [] })
      return
    }
    setAviso(null)
    onEnviar(datos)
  }

  return (
    <form className="historia__formulario" onSubmit={alEnviar} noValidate>
      <p className="fisioterapia__subtitulo">Cerrar plan</p>
      {aviso && <Alerta titulo="Faltan datos" {...aviso} />}
      <div className="historia__campos">
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-estado`}>
            Cómo termina
          </label>
          <select
            id={`${idCampo}-estado`}
            className="campo__control"
            value={datos.estado}
            disabled={enviando}
            onChange={(evento) => setDatos((previos) => ({ ...previos, estado: evento.target.value }))}
          >
            <option value="COMPLETADO">Completado</option>
            <option value="ABANDONADO">Abandonado</option>
          </select>
        </div>
        <div className="campo historia__campo--ancho">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
            Motivo {abandona ? '(obligatorio)' : '(opcional)'}
          </label>
          <textarea
            id={`${idCampo}-motivo`}
            className="campo__control"
            maxLength={2000}
            value={datos.motivo}
            disabled={enviando}
            onChange={(evento) => setDatos((previos) => ({ ...previos, motivo: evento.target.value }))}
          />
        </div>
      </div>
      <div className="historia__acciones">
        <button type="button" className="boton boton--secundario" disabled={enviando} onClick={onCancelar}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Cerrando…' : 'Cerrar plan'}
        </button>
      </div>
    </form>
  )
}
