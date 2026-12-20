import { useId, useState } from 'react'
import { Link } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministrador, puedeCobrar } from '../auth/roles.js'
import { FormularioAnulacion, FormularioCobro } from '../citas/PagoCita.jsx'
import { formatearFechaHora, hoyLocal } from '../citas/citas.js'
import '../citas/citas.css'
import { listarSedes } from '../pacientes/api.js'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import { etiquetaDeMetodoPago } from '../ventas/ventas.js'
import {
  abandonarPaquete,
  anularPagoCuota,
  asignarPaquete,
  listarPaquetes,
  listarPaquetesDelPaciente,
  pagarCuota,
} from './api.js'
import {
  ESTADOS_CUOTA,
  ESTADOS_PAQUETE,
  describirProcedimientos,
  fechaCorta,
  importesDeCuotas,
  vencimientosPropuestos,
} from './datosPaquete.js'
import { describirError } from './errores.js'
import './paquetes.css'

/**
 * Paquetes del paciente en su ficha (reunion del 2026-10-08, ADR-125): de
 * todas las sedes, con sesiones usadas, cuotas pagadas y pendientes. Quien
 * cobra (Recepcion y la administracion) asigna, cobra cuotas, anula el cobro
 * y abandona, solo en los paquetes de sus sedes; Caja solo lo consulta.
 */
export default function PaquetesDelPaciente({ idPaciente, usuario, token }) {
  const gestiona = puedeCobrar(usuario)
  const [asignando, setAsignando] = useState(false)
  const { datos, error, cargando, actualizar } = useConsulta(
    (senal) => listarPaquetesDelPaciente(idPaciente, token, senal),
    [idPaciente, token],
    { traducir: describirError }
  )
  const paquetes = datos ?? []

  function reemplazar(paquete) {
    actualizar((previos) => previos.map((uno) => (uno.id === paquete.id ? paquete : uno)))
  }

  const operaEnSede = (idSede) => esAdministrador(usuario) || usuario.sedes.some((sede) => sede.id === idSede)

  return (
    <section className="tarjeta paquetes__del-paciente" aria-labelledby={`paquetes-${idPaciente}`}>
      <div className="paquetes__tarjeta-cabecera">
        <h2 className="tarjeta__titulo" id={`paquetes-${idPaciente}`}>
          Paquetes
        </h2>
        {gestiona && !asignando && (
          <button type="button" className="boton boton--secundario" onClick={() => setAsignando(true)}>
            <Icono nombre="mas" />
            Asignar paquete
          </button>
        )}
      </div>
      <p className="tarjeta__descripcion">
        Cada atención usa una sesión del procedimiento que se hizo, en cualquier sede, y no se cobra aparte. Las cuotas se cobran
        en la sede donde se vendió el paquete.
      </p>

      {asignando && (
        <FormularioAsignar
          idPaciente={idPaciente}
          usuario={usuario}
          token={token}
          alAsignar={(paquete) => {
            actualizar((previos) => [paquete, ...previos])
            setAsignando(false)
          }}
          alCancelar={() => setAsignando(false)}
        />
      )}

      {error && <Alerta titulo="No se pudieron cargar los paquetes" {...error} />}
      {!error && cargando && <p className="campo__ayuda">Cargando los paquetes…</p>}
      {!error && !cargando && paquetes.length === 0 && !asignando && (
        <p className="campo__ayuda">Sin paquetes.</p>
      )}

      {paquetes.map((paquete) => (
        <Paquete
          key={paquete.id}
          paquete={paquete}
          token={token}
          puedeOperar={gestiona && operaEnSede(paquete.sede.id)}
          alCambiar={reemplazar}
        />
      ))}
    </section>
  )
}

function Paquete({ paquete, token, puedeOperar, alCambiar }) {
  const [cobrando, setCobrando] = useState(null)
  const [anulando, setAnulando] = useState(null)
  const [abandonando, setAbandonando] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const [error, setError] = useState(null)
  const estado = ESTADOS_PAQUETE[paquete.estado]

  async function ejecutar(accion) {
    setError(null)
    setOcupado(true)
    try {
      alCambiar(await accion())
      setCobrando(null)
      setAnulando(null)
      setAbandonando(false)
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(false)
    }
  }

  return (
    <article className="paquetes__paquete" aria-label={`Paquete ${paquete.nombre}`}>
      <div className="paquetes__tarjeta-cabecera">
        <h3 className="paquetes__nombre">{paquete.nombre}</h3>
        <span className={`etiqueta ${estado.clase}`}>{estado.etiqueta}</span>
      </div>
      <p className="paquetes__resumen">
        <span>
          <strong>
            {paquete.sesionesUsadas} de {paquete.sesiones}
          </strong>{' '}
          {paquete.procedimientos.length === 1
            ? `sesiones de ${paquete.procedimientos[0].procedimiento.nombre}`
            : `sesiones: ${paquete.procedimientos
                .map((uno) => `${uno.procedimiento.nombre} ${uno.sesionesUsadas} de ${uno.sesiones}`)
                .join(' · ')}`}
        </span>
        <span>
          <strong>
            {paquete.cuotasPagadas} de {paquete.cuotas.length}
          </strong>{' '}
          cuotas pagadas
          {paquete.cuotasPendientes > 0 && ` · debe ${formatearPrecio(paquete.saldoPendiente)}`}
        </span>
        <span>
          {formatearPrecio(paquete.precio)} · vendido en {paquete.sede.nombre} el{' '}
          {formatearFechaHora(paquete.asignadoEn)} por {paquete.asignadoPor}
        </span>
      </p>
      {paquete.estado === 'ABANDONADO' && (
        <p className="campo__ayuda">
          Abandonado el {formatearFechaHora(paquete.abandonadoEn)} por {paquete.abandonadoPor}: {paquete.motivoAbandono}.
          Las cuotas pendientes se siguen debiendo.
        </p>
      )}

      {error && <Alerta titulo="No se pudo completar" {...error} />}

      <div className="listado__desplazable">
        <table className="tabla paquetes__cuotas">
          <thead>
            <tr>
              <th scope="col">Cuota</th>
              <th scope="col">Importe</th>
              <th scope="col">Vence</th>
              <th scope="col">Estado</th>
              <th scope="col">Pago</th>
              {puedeOperar && (
                <th scope="col">
                  <span className="solo-lectores">Acciones</span>
                </th>
              )}
            </tr>
          </thead>
          <tbody>
            {paquete.cuotas.map((cuota) => {
              const estadoCuota = ESTADOS_CUOTA[cuota.estado]
              const pagoVigente = cuota.estado === 'PAGADA'
              return (
                <tr key={cuota.numero}>
                  <th scope="row">
                    {cuota.numero} de {paquete.cuotas.length}
                  </th>
                  <td>{formatearPrecio(cuota.importe)}</td>
                  <td>{fechaCorta(cuota.venceEl)}</td>
                  <td>
                    <span className={`etiqueta ${estadoCuota.clase}`}>{estadoCuota.etiqueta}</span>
                  </td>
                  <td>
                    {pagoVigente
                      ? `${formatearPrecio(cuota.pago.monto)} · ${etiquetaDeMetodoPago(cuota.pago.metodo)}`
                      : cuota.pago
                        ? 'Pago anulado'
                        : '—'}
                  </td>
                  {puedeOperar && (
                    <td>
                      {pagoVigente ? (
                        <button
                          type="button"
                          className="boton boton--fantasma"
                          disabled={ocupado}
                          onClick={() => {
                            setCobrando(null)
                            setAnulando(cuota.numero)
                          }}
                        >
                          Anular pago
                        </button>
                      ) : (
                        <button
                          type="button"
                          className="boton boton--secundario"
                          disabled={ocupado}
                          onClick={() => {
                            setAnulando(null)
                            setCobrando(cuota.numero)
                          }}
                        >
                          Cobrar cuota {cuota.numero}
                        </button>
                      )}
                    </td>
                  )}
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>

      {cobrando !== null && (
        <div className="paquetes__accion">
          <h4 className="paquetes__accion-titulo">Cobrar la cuota {cobrando}</h4>
          <FormularioCobro
            importe={Number(paquete.cuotas.find((cuota) => cuota.numero === cobrando).importe)}
            textoEnviar="Registrar cobro"
            ocupado={ocupado}
            onEnviar={(datosCobro) => ejecutar(() => pagarCuota(paquete.id, cobrando, datosCobro, token))}
          />
        </div>
      )}
      {anulando !== null && (
        <div className="paquetes__accion">
          <h4 className="paquetes__accion-titulo">Anular el pago de la cuota {anulando}</h4>
          <FormularioAnulacion
            ocupado={ocupado}
            descripcion="Anular exige motivo y deja la cuota pendiente de nuevo. Queda auditado."
            onEnviar={(motivo) => ejecutar(() => anularPagoCuota(paquete.id, anulando, motivo, token))}
          />
        </div>
      )}

      {paquete.sesionesDetalle.length > 0 && (
        <ol className="paquetes__sesiones" aria-label="Sesiones usadas">
          {paquete.sesionesDetalle.map((sesion) => (
            <li key={sesion.numero}>
              <Link to={`/citas/${sesion.idCita}`}>
                Sesión {sesion.numero}: {formatearFechaHora(sesion.fecha)} · {sesion.sede}
                {paquete.procedimientos.length > 1 && sesion.procedimiento ? ` · ${sesion.procedimiento}` : ''}
              </Link>
            </li>
          ))}
        </ol>
      )}

      {puedeOperar && paquete.estado === 'ACTIVO' && !abandonando && (
        <button
          type="button"
          className="boton boton--fantasma paquetes__abandonar"
          onClick={() => setAbandonando(true)}
        >
          Marcar como abandonado
        </button>
      )}
      {abandonando && (
        <FormularioAbandono
          ocupado={ocupado}
          alEnviar={(motivo) => ejecutar(() => abandonarPaquete(paquete.id, motivo, token))}
          alCancelar={() => setAbandonando(false)}
        />
      )}
    </article>
  )
}

function FormularioAbandono({ ocupado, alEnviar, alCancelar }) {
  const idCampo = useId()
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState(null)

  return (
    <form
      className="paquetes__accion"
      noValidate
      onSubmit={(evento) => {
        evento.preventDefault()
        if (!motivo.trim()) {
          setError('Indica por qué el paciente deja el paquete.')
          return
        }
        alEnviar(motivo.trim())
      }}
    >
      <p className="tarjeta__descripcion">
        Ya no usará más sesiones de este paquete. Las cuotas pendientes se siguen debiendo.
      </p>
      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
          Motivo del abandono
        </label>
        <input
          id={`${idCampo}-motivo`}
          className="campo__control"
          maxLength={2000}
          value={motivo}
          disabled={ocupado}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
        {error && <p className="campo__error">{error}</p>}
      </div>
      <div className="paquetes__pie">
        <button type="button" className="boton boton--secundario" onClick={alCancelar} disabled={ocupado}>
          Cancelar
        </button>
        <button type="submit" className="boton" disabled={ocupado}>
          Marcar como abandonado
        </button>
      </div>
    </form>
  )
}

/**
 * Asignar un paquete del catalogo: en que sede se vende (una de las del
 * usuario, activa) y cuando vence cada cuota. Los vencimientos se proponen
 * mensuales desde hoy y se cambian uno a uno.
 */
function FormularioAsignar({ idPaciente, usuario, token, alAsignar, alCancelar }) {
  const idCampo = useId()
  const administrador = esAdministrador(usuario)
  const catalogo = useConsulta((senal) => listarPaquetes(token, senal), [token], { traducir: describirError })
  const consultaSedes = useConsulta((senal) => listarSedes(token, senal), [token], {
    activa: administrador,
    traducir: describirError,
  })
  const sedes = (administrador ? (consultaSedes.datos ?? []) : usuario.sedes).filter((sede) => sede.activa !== false)
  const activos = (catalogo.datos ?? []).filter((paquete) => paquete.activo)

  const [idPaquete, setIdPaquete] = useState('')
  const [idSedeElegida, setIdSede] = useState('')
  const [vencimientos, setVencimientos] = useState([])
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idSede = idSedeElegida || (sedes.length === 1 ? String(sedes[0].id) : '')
  const elegido = activos.find((paquete) => String(paquete.id) === idPaquete)
  const importes = elegido ? importesDeCuotas(elegido.precio, elegido.numeroCuotas) : []

  function elegirPaquete(valor) {
    setIdPaquete(valor)
    const paquete = activos.find((uno) => String(uno.id) === valor)
    setVencimientos(paquete ? vencimientosPropuestos(hoyLocal(), paquete.numeroCuotas) : [])
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    if (!elegido || !idSede || vencimientos.some((fecha) => !fecha)) {
      setError({ mensaje: 'Elige el paquete, la sede y la fecha de vencimiento de cada cuota.', detalles: [] })
      return
    }
    setError(null)
    setEnviando(true)
    try {
      alAsignar(
        await asignarPaquete(
          idPaciente,
          { idPaquete: elegido.id, idSede: Number(idSede), vencimientos },
          token
        )
      )
    } catch (causa) {
      setError(describirError(causa))
      setEnviando(false)
    }
  }

  return (
    <form className="paquetes__accion" onSubmit={alEnviar} noValidate>
      <h3 className="paquetes__accion-titulo">Asignar paquete</h3>
      {error && <Alerta titulo="No se pudo asignar" {...error} />}
      {catalogo.error && <Alerta titulo="No se pudo cargar el catálogo" {...catalogo.error} />}
      <div className="paquetes__campos">
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-paquete`}>
            Paquete
          </label>
          <select
            id={`${idCampo}-paquete`}
            className="campo__control"
            value={idPaquete}
            disabled={enviando}
            onChange={(evento) => elegirPaquete(evento.target.value)}
          >
            <option value="">Elige un paquete</option>
            {activos.map((paquete) => (
              <option key={paquete.id} value={paquete.id}>
                {paquete.nombre} · {describirProcedimientos(paquete)} · {formatearPrecio(paquete.precio)}
              </option>
            ))}
          </select>
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-sede`}>
            Sede que lo vende
          </label>
          <select
            id={`${idCampo}-sede`}
            className="campo__control"
            value={idSede}
            disabled={enviando}
            onChange={(evento) => setIdSede(evento.target.value)}
          >
            <option value="">Elige una sede</option>
            {sedes.map((sede) => (
              <option key={sede.id} value={sede.id}>
                {sede.nombre}
              </option>
            ))}
          </select>
          <p className="campo__ayuda">Cobra las cuotas.</p>
        </div>
      </div>

      {elegido && (
        <fieldset className="paquetes__vencimientos">
          <legend className="campo__etiqueta">Vencimiento de cada cuota</legend>
          {vencimientos.map((fecha, indice) => (
            <div className="campo" key={indice}>
              <label className="campo__etiqueta" htmlFor={`${idCampo}-cuota-${indice}`}>
                Cuota {indice + 1} · {formatearPrecio(importes[indice])}
              </label>
              <input
                id={`${idCampo}-cuota-${indice}`}
                className="campo__control"
                type="date"
                value={fecha}
                disabled={enviando}
                onChange={(evento) =>
                  setVencimientos((previas) =>
                    previas.map((anterior, posicion) => (posicion === indice ? evento.target.value : anterior))
                  )
                }
              />
            </div>
          ))}
        </fieldset>
      )}

      <div className="paquetes__pie">
        <button type="button" className="boton boton--secundario" onClick={alCancelar} disabled={enviando}>
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Asignando…' : 'Asignar paquete'}
        </button>
      </div>
    </form>
  )
}
