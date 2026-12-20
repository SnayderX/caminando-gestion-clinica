import { useId, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useConfirmacion } from '../../shared/useConfirmacion.jsx'
import { esAdministracion } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import {
  listarEspecialistas,
  modificarCita,
  obtenerAgendaEspecialista,
  obtenerCita,
} from './api.js'
import {
  avisoDeCruce,
  citasQueSeCruzan,
  claseDeEstado,
  etiquetaDeEstado,
  fechaLarga,
  finDelDia,
  horaCorta,
  hoyLocal,
  inicioDelDia,
  isoALocal,
  localAIso,
  nombreEspecialista,
  nombrePaciente,
} from './citas.js'
import { especialistasDeApoyo, origenDeApoyo } from './especialistasDeApoyo.js'
import { describirError } from './errores.js'
import CampoHora from './CampoHora.jsx'
import LineaDelDia, { DuracionRapida } from './LineaDelDia.jsx'
import './citas.css'


/**
 * Modificacion o reprogramacion de una cita (RF-09; CU-08). Solo se admite
 * mientras esta Disponible o Pendiente (RB-10); el backend es quien lo
 * decide.
 */
export default function PaginaReprogramarCita() {
  const { id } = useParams()
  const { usuario, token } = useAuth()
  // Un día pasado lo regularizan el Administrador y el Jefe de área en su sede (RB-35, ADR-123).
  const regularizaDiasPasados = esAdministracion(usuario)
  const navegar = useNavigate()
  const idCampo = useId()

  // Los especialistas se piden con la sede de la cita, asi que dependen de
  // haberla cargado antes: una sola consulta con las dos cosas.
  const {
    datos,
    error: errorCarga,
    cargando,
  } = useConsulta(
    async (senal) => {
      const cita = await obtenerCita(id, token, senal)
      // Todos, no solo los de la sede: el de apoyo de otra sede (decision del
      // 2026-12-14) se ofrece con la casilla, y el actual puede ser uno de ellos.
      const [deLaSede, todos] = await Promise.all([
        listarEspecialistas({ idSede: cita.sede.id }, token, senal),
        listarEspecialistas({}, token, senal),
      ])
      return { cita, deLaSede, deApoyo: especialistasDeApoyo(todos, deLaSede), todos }
    },
    [id, token],
    { traducir: describirError }
  )

  // El formulario arranca con los valores de la cita y solo existe como
  // estado propio cuando el usuario lo toca.
  const [formulario, setFormulario] = useState(null)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [dialogo, confirmar] = useConfirmacion()
  const [verOtrasSedes, setVerOtrasSedes] = useState(false)

  const valores =
    formulario ??
    (datos
      ? {
          // Sin asignar, se elige aqui a quien la atiende (decision del 2026-12-10).
          idEspecialista: datos.cita.especialista ? String(datos.cita.especialista.id) : '',
          fechaHoraInicio: isoALocal(datos.cita.fechaHoraInicio),
          duracionMinutos: String(datos.cita.duracionMinutos),
          motivoCambio: '',
          solicitado: Boolean(datos.cita.especialistaSolicitado),
        }
      : { idEspecialista: '', fechaHoraInicio: '', duracionMinutos: '', motivoCambio: '', solicitado: false })
  const { idEspecialista, fechaHoraInicio, duracionMinutos, motivoCambio, solicitado } = valores

  // Agenda del especialista destino en el dia elegido, en todas sus sedes
  // (reunion con el cliente del 2026-09-04): para verla antes de mover la
  // cita y saber si a esa hora esta libre. Se vuelve a pedir al cambiar de
  // especialista o de dia, no de hora.
  const dia = fechaValida(fechaHoraInicio.slice(0, 10))
  const consultaAgenda = useConsulta(
    (senal) =>
      obtenerAgendaEspecialista(
        { idEspecialista, desde: inicioDelDia(dia), hasta: finDelDia(dia) },
        token,
        senal
      ),
    [idEspecialista, dia, token],
    { activa: Boolean(idEspecialista && dia), traducir: describirError }
  )

  const inicioIso = localAIso(fechaHoraInicio)
  const finIso =
    inicioIso && Number(duracionMinutos) > 0
      ? new Date(new Date(inicioIso).getTime() + Number(duracionMinutos) * 60000).toISOString()
      : null
  const cruces = useMemo(
    () => citasQueSeCruzan(consultaAgenda.datos?.citas ?? [], inicioIso, finIso, id),
    [consultaAgenda.datos, inicioIso, finIso, id]
  )

  function cambiar(clave, valor) {
    setFormulario({ ...valores, [clave]: valor })
  }

  // Lo que el paciente pidio se refiere al especialista (2026-12-12): con
  // otro se desmarca, y con el de la cita vuelve a como estaba.
  function cambiarEspecialista(valor) {
    const delaCita = datos.cita.especialista && String(datos.cita.especialista.id) === String(valor)
    setFormulario({
      ...valores,
      idEspecialista: valor,
      solicitado: delaCita ? Boolean(datos.cita.especialistaSolicitado) : false,
    })
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const inicio = localAIso(fechaHoraInicio)
    if (!idEspecialista || !inicio || !duracionMinutos) {
      setError({
        mensaje: 'Completa el especialista, la fecha y la duración.',
        detalles: [],
      })
      return
    }

    // Horario ocupado: se guarda igual solo si lo confirman (2026-12-15).
    if (cruces.length > 0 && !(await confirmarCruce(cruces))) return
    await guardar(inicio, cruces.length > 0)
  }

  async function guardar(inicio, permitirCruce) {
    setError(null)
    setEnviando(true)
    try {
      // El procedimiento previsto (ADR-103) se conserva mientras el
      // especialista sea el mismo; con otro podria no ser de su especialidad.
      const mismoEspecialista =
        !datos.cita.especialista || String(datos.cita.especialista.id) === String(idEspecialista)
      await modificarCita(
        id,
        {
          idEspecialista: Number(idEspecialista),
          fechaHoraInicio: inicio,
          duracionMinutos: Number(duracionMinutos),
          idProcedimientoPrevisto: mismoEspecialista ? (datos.cita.procedimientoPrevisto?.id ?? null) : null,
          // Queda en el historial de la cita (reunion del 2026-10-08, ADR-124).
          motivoCambio: motivoCambio.trim() || null,
          especialistaSolicitado: solicitado,
          permitirCruce,
        },
        token
      )
      // De vuelta a la agenda, en el dia al que se movio la cita, con la cita resaltada.
      navegar(
        `/citas?idSede=${datos.cita.sede.id}&fecha=${fechaHoraInicio.slice(0, 10)}&resaltar=${id}`,
        { replace: true }
      )
    } catch (causa) {
      // Otra cita entro mientras se editaba: el mismo aviso.
      if (causa?.codigo === 'cita_superpuesta' && !permitirCruce) {
        setEnviando(false)
        if (await confirmarCruce([])) await guardar(inicio, true)
        return
      }
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  async function confirmarCruce(conQuien) {
    const especialista = datos.todos.find((uno) => String(uno.id) === String(idEspecialista))
    const seguir = await confirmar(avisoDeCruce(especialista, conQuien))
    // Despues de que el dialogo devuelva el foco al boton: lleva a cambiar la hora.
    if (!seguir) setTimeout(() => document.getElementById(`${idCampo}-inicio`)?.focus(), 0)
    return seguir
  }

  if (cargando) {
    return (
      <div className="pagina citas">
        <p className="citas__vacio">Cargando la cita…</p>
      </div>
    )
  }

  if (errorCarga) {
    return (
      <div className="pagina citas">
        <Link className="citas__volver" to="/citas">
          ← Citas y agenda
        </Link>
        <Alerta titulo="No se pudo abrir" {...errorCarga} />
      </div>
    )
  }

  const { cita, deLaSede, deApoyo } = datos
  // El actual se ve aunque sea de otra sede: sin el, el selector quedaria mal.
  const actualDeApoyo = deApoyo.some((uno) => String(uno.id) === String(idEspecialista))
  const mostrarApoyo = verOtrasSedes || actualDeApoyo

  return (
    <div className="pagina citas">
      <header className="pagina__encabezado">
        <Link className="citas__volver" to={`/citas/${id}`}>
          ← Detalle de la cita
        </Link>
        <h1 className="pagina__titulo">Modificar / reprogramar cita</h1>
        <p className="pagina__subtitulo">
          {cita.sede.codigo} · {cita.sede.nombre}. La sede no se modifica.
        </p>
      </header>

      <form
        className="tarjeta citas__formulario"
        onSubmit={alEnviar}
        noValidate
      >
        {error && <Alerta titulo="No se pudo guardar" {...error} />}

        <div className="citas__campos">
          <div className="campo">
            <label
              className="campo__etiqueta"
              htmlFor={`${idCampo}-especialista`}
            >
              Especialista
            </label>
            <select
              id={`${idCampo}-especialista`}
              className="campo__control"
              value={idEspecialista}
              disabled={enviando}
              onChange={(evento) => cambiarEspecialista(evento.target.value)}
            >
              {idEspecialista === '' && <option value="">Elige quién la atiende</option>}
              {deLaSede.map((especialista) => (
                <option key={especialista.id} value={especialista.id}>
                  {nombreEspecialista(especialista)}
                </option>
              ))}
              {mostrarApoyo && deApoyo.length > 0 && (
                <optgroup label="De otras sedes (vienen de apoyo)">
                  {deApoyo.map((especialista) => (
                    <option key={especialista.id} value={especialista.id}>
                      {nombreEspecialista(especialista)} · {origenDeApoyo(especialista)}
                    </option>
                  ))}
                </optgroup>
              )}
            </select>
            <label className="casilla">
              <input
                type="checkbox"
                checked={mostrarApoyo}
                disabled={enviando || actualDeApoyo}
                onChange={(evento) => setVerOtrasSedes(evento.target.checked)}
              />
              Ver especialistas de otras sedes (vienen de apoyo)
            </label>
            {idEspecialista && (
              <label className="casilla citas__solicitado">
                <input
                  type="checkbox"
                  checked={solicitado}
                  disabled={enviando}
                  onChange={(evento) => cambiar('solicitado', evento.target.checked)}
                />
                <Icono nombre="pies" tamano={18} />
                El paciente pidió a este especialista
              </label>
            )}
          </div>

          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-fecha`}>
              Fecha
            </label>
            <input
              id={`${idCampo}-fecha`}
              className="campo__control"
              type="date"
              min={regularizaDiasPasados ? undefined : hoyLocal()}
              value={fechaHoraInicio.slice(0, 10)}
              disabled={enviando}
              onChange={(evento) =>
                cambiar('fechaHoraInicio', evento.target.value ? `${evento.target.value}T${fechaHoraInicio.slice(11, 16)}` : '')
              }
            />
            {!regularizaDiasPasados && (
              <p className="campo__ayuda">
                Hoy, a cualquier hora, o un día futuro. Una cita de un día anterior solo la
                registra Administración.
              </p>
            )}
          </div>

          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-inicio`}>
              Hora de inicio
            </label>
            <CampoHora
              id={`${idCampo}-inicio`}
              valor={fechaHoraInicio.slice(11, 16)}
              citas={(consultaAgenda.datos?.citas ?? []).filter((otra) => String(otra.id) !== String(id))}
              duracion={duracionMinutos}
              esHoy={fechaHoraInicio.slice(0, 10) === hoyLocal()}
              deshabilitado={enviando}
              alCambiar={(nueva) => cambiar('fechaHoraInicio', `${fechaHoraInicio.slice(0, 10)}T${nueva}`)}
            />
          </div>

          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-duracion`}>
              Duración (minutos)
            </label>
            <input
              id={`${idCampo}-duracion`}
              className="campo__control"
              type="number"
              min="1"
              value={duracionMinutos}
              disabled={enviando}
              onChange={(evento) => cambiar('duracionMinutos', evento.target.value)}
            />
            <DuracionRapida
              valor={duracionMinutos}
              deshabilitado={enviando}
              alElegir={(minutos) => cambiar('duracionMinutos', minutos)}
            />
          </div>
        </div>

        {idEspecialista && dia && (
          <LineaDelDia
            // La propia cita no ocupa: es la que se mueve.
            citas={(consultaAgenda.datos?.citas ?? []).filter((otra) => String(otra.id) !== String(id))}
            hora={fechaHoraInicio.slice(11, 16)}
            duracion={duracionMinutos}
            esHoy={dia === hoyLocal()}
            deshabilitado={enviando}
            alElegir={(nueva) => cambiar('fechaHoraInicio', `${dia}T${nueva}`)}
          />
        )}

        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
            Motivo del cambio (opcional)
          </label>
          <textarea
            id={`${idCampo}-motivo`}
            className="campo__control"
            rows={2}
            maxLength={2000}
            value={motivoCambio}
            disabled={enviando}
            onChange={(evento) => cambiar('motivoCambio', evento.target.value)}
          />
          <p className="campo__ayuda">Queda en el historial de la cita.</p>
        </div>

        <Disponibilidad
          agenda={consultaAgenda}
          cruces={cruces}
          inicioIso={inicioIso}
          finIso={finIso}
        />

        <div className="citas__pie-formulario">
          <Link className="boton boton--secundario" to={`/citas/${id}`}>
            Cancelar
          </Link>
          <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Guardando…' : 'Guardar cambios'}
          </button>
        </div>
      </form>

      <AgendaDestino agenda={consultaAgenda} dia={dia} idCita={id} />
      {dialogo}
    </div>
  )
}

/** `YYYY-MM-DD` tal cual si es una fecha bien formada; si no, nulo. */
function fechaValida(texto) {
  return texto && /^\d{4}-\d{2}-\d{2}$/.test(texto) && !Number.isNaN(Date.parse(`${texto}T12:00:00`))
    ? texto
    : null
}

/**
 * Si el especialista destino esta libre a la hora elegida: sin otra cita
 * solapada en ninguna de sus sedes. Es un aviso anticipado; la validacion
 * que manda es la del backend al guardar.
 */
function Disponibilidad({ agenda, cruces, inicioIso, finIso }) {
  if (!inicioIso || !finIso || !agenda.datos) return null

  if (cruces.length === 0) {
    return (
      <p className="citas__disponibilidad citas__disponibilidad--libre" role="status">
        <Icono nombre="verificado" tamano={18} />
        <span>
          <strong>Disponible</strong> de {horaCorta(inicioIso)} a {horaCorta(finIso)}: sin otra cita a
          esa hora en ninguna de sus sedes.
        </span>
      </p>
    )
  }

  const cruce = cruces[0]
  return (
    <p className="citas__disponibilidad citas__disponibilidad--ocupado" role="status">
      <Icono nombre="alerta" tamano={18} />
      <span>
        <strong>Ocupado</strong>: ya tiene una cita en {cruce.sede.nombre} de{' '}
        {horaCorta(cruce.fechaHoraInicio)} a {horaCorta(cruce.fechaHoraFin)}
        {cruces.length > 1 ? ` y ${cruces.length - 1} más` : ''}.
      </span>
    </p>
  )
}

/**
 * Agenda del especialista destino en el dia elegido, sede por sede (RB-05).
 * De una sede a la que el usuario no tiene acceso solo se ve que esta
 * ocupado (RB-04): el backend no manda al paciente.
 */
function AgendaDestino({ agenda, dia, idCita }) {
  if (!dia) return null

  const { datos, error, cargando } = agenda

  return (
    <section className="tarjeta citas__agenda-destino" aria-labelledby="agenda-destino-titulo">
      <div className="citas__panel-titulo">
        <Icono nombre="citas" tamano={18} />
        <h2 className="tarjeta__titulo" id="agenda-destino-titulo">
          {datos ? `Agenda de ${nombreEspecialista(datos.especialista)}` : 'Agenda del especialista'}
          {' · '}
          {fechaLarga(dia)}
        </h2>
      </div>
      <p className="tarjeta__descripcion">
        En todas sus sedes, para no agendarle encima en otra.
      </p>

      {error && <Alerta titulo="No se pudo cargar su agenda" {...error} />}
      {!error && cargando && <p className="citas__vacio">Cargando su agenda…</p>}

      {!error && !cargando && datos && (
        <div className="citas__sedes-agenda">
          {datos.sedes.map((sede) => {
            const citasDeLaSede = datos.citas.filter((cita) => cita.sede.id === sede.id)
            return (
              <div key={sede.id} className="citas__sede-agenda">
                <h3 className="citas__sede-agenda-titulo">
                  {sede.codigo} · {sede.nombre}
                  <span className="citas__total">{citasDeLaSede.length}</span>
                </h3>
                {citasDeLaSede.length === 0 ? (
                  <p className="campo__ayuda">Sin citas ese día.</p>
                ) : (
                  <ul className="citas__ocupaciones">
                    {citasDeLaSede.map((cita) => (
                      <Ocupacion key={cita.id} cita={cita} esLaCita={String(cita.id) === String(idCita)} />
                    ))}
                  </ul>
                )}
              </div>
            )
          })}
        </div>
      )}
    </section>
  )
}

function Ocupacion({ cita, esLaCita }) {
  const quien =
    cita.estado === 'DISPONIBLE'
      ? 'Libre'
      : cita.pacienteVisible
        ? nombrePaciente(cita.paciente)
        : 'Paciente de otra sede'

  return (
    <li className={`citas__ocupacion${esLaCita ? ' citas__ocupacion--actual' : ''}`}>
      <span className="citas__ocupacion-hora">
        {horaCorta(cita.fechaHoraInicio)} – {horaCorta(cita.fechaHoraFin)}
      </span>
      <span className="citas__ocupacion-quien">{quien}</span>
      {esLaCita ? (
        <span className="etiqueta etiqueta--primaria">Esta cita</span>
      ) : (
        <span className={`etiqueta ${claseDeEstado(cita.estado)}`}>{etiquetaDeEstado(cita.estado)}</span>
      )}
    </li>
  )
}
