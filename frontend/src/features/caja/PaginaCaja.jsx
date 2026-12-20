import { useId, useState } from 'react'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { esAdministracion, esAdministrador } from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarSedes } from '../pacientes/api.js'
import { cerrarCaja, descargarCierre, listarCierres, resumenDelDia } from './api.js'
import {
  describirDiferencia,
  diferenciaDe,
  entregarArchivo,
  fechaHoraDe,
  formatearFecha,
  formatearPrecio,
  horaDe,
  hoyLocal,
  primerDiaDelMes,
  sumarDias,
  validarCierre,
} from './caja.js'
import { iconoDeMetodoPago } from '../ventas/ventas.js'
import { describirError } from './errores.js'
import './caja.css'
import MetodoDelPago from '../ventas/MetodoDelPago.jsx'
import { precioCambiado } from '../citas/citas.js'

const PESTANA_DIA = 'dia'
const PESTANA_CIERRES = 'cierres'

/**
 * Caja (RF-18, ADR-115): lo cobrado en una sede y un dia, por metodo y por
 * tipo, y el cierre con arqueo de efectivo. Caja y Administracion la ven y
 * cierran (decision 14 del equipo, 2026-09-13); el backend lo exige y el
 * Administrador elige entre todas las sedes (ADR-055).
 *
 * Los totales se recalculan de los pagos en cada consulta; el cierre solo
 * congela el arqueo. Un dia cerrado ya no admite pagos salvo al
 * Administrador, asi que cerrar es una accion que se confirma en pantalla.
 */
export default function PaginaCaja() {
  const { usuario, token } = useAuth()
  const administrador = esAdministrador(usuario)
  const idCampo = useId()
  const [pestana, setPestana] = useState(PESTANA_DIA)
  const [idSedeElegida, setIdSede] = useState(undefined)
  const [fecha, setFecha] = useState(hoyLocal)

  const consultaSedes = useConsulta((senal) => listarSedes(token, senal), [token], {
    activa: administrador,
    traducir: describirError,
  })
  const sedes = administrador ? (consultaSedes.datos ?? []) : usuario.sedes
  const idSede = idSedeElegida === undefined ? (sedes[0]?.id ?? '') : idSedeElegida
  const sedeActual = sedes.find((sede) => String(sede.id) === String(idSede))
  const hoy = hoyLocal()

  return (
    <div className="pagina caja">
      <header className="pagina__encabezado">
        <h1 className="pagina__titulo">Caja</h1>
        <p className="pagina__subtitulo">
          {sedeActual ? `Sede ${sedeActual.nombre}. ` : ''}
          Lo cobrado cada día por método y por concepto, y el cierre con arqueo de efectivo.
        </p>
      </header>

      <div className="caja__herramientas">
        <select
          className="selector"
          aria-label="Sede"
          value={idSede}
          onChange={(evento) => setIdSede(evento.target.value)}
        >
          <option value="">Elige una sede</option>
          {sedes.map((sede) => (
            <option key={sede.id} value={sede.id}>
              {sede.codigo} · {sede.nombre}
            </option>
          ))}
        </select>
        {pestana === PESTANA_DIA && (
          <span className="caja__fecha">
            <button
              type="button"
              className="boton boton--fantasma"
              aria-label="Día anterior"
              onClick={() => setFecha((actual) => sumarDias(actual, -1))}
            >
              <Icono nombre="antes" tamano={18} />
            </button>
            <label className="solo-lectores" htmlFor={`${idCampo}-fecha`}>
              Fecha
            </label>
            <input
              id={`${idCampo}-fecha`}
              type="date"
              value={fecha}
              max={hoy}
              onChange={(evento) => evento.target.value && setFecha(evento.target.value)}
            />
            <button
              type="button"
              className="boton boton--fantasma"
              aria-label="Día siguiente"
              disabled={fecha >= hoy}
              onClick={() => setFecha((actual) => sumarDias(actual, 1))}
            >
              <Icono nombre="despues" tamano={18} />
            </button>
            <button
              type="button"
              className="boton boton--secundario"
              disabled={fecha === hoy}
              onClick={() => setFecha(hoy)}
            >
              Hoy
            </button>
          </span>
        )}
      </div>

      <div className="pestanas" role="tablist" aria-label="Secciones de caja">
        <button
          type="button"
          role="tab"
          className="pestana"
          aria-selected={pestana === PESTANA_DIA}
          onClick={() => setPestana(PESTANA_DIA)}
        >
          Caja del día
        </button>
        <button
          type="button"
          role="tab"
          className="pestana"
          aria-selected={pestana === PESTANA_CIERRES}
          onClick={() => setPestana(PESTANA_CIERRES)}
        >
          Cierres
        </button>
      </div>

      {consultaSedes.error && (
        <Alerta titulo="No se pudieron cargar las sedes" {...consultaSedes.error} />
      )}
      {!idSede && !consultaSedes.cargando && (
        <p className="caja__vacio">Elige una sede para ver su caja.</p>
      )}

      {idSede && pestana === PESTANA_DIA && (
        <CajaDelDia
          idSede={idSede}
          fecha={fecha}
          token={token}
          administracion={esAdministracion(usuario)}
        />
      )}
      {idSede && pestana === PESTANA_CIERRES && (
        <Cierres idSede={idSede} token={token} />
      )}
    </div>
  )
}

function CajaDelDia({ idSede, fecha, token, administracion }) {
  const [version, setVersion] = useState(0)
  const { datos, error, cargando } = useConsulta(
    (senal) => resumenDelDia({ idSede, fecha }, token, senal),
    [idSede, fecha, token, version],
    { traducir: describirError }
  )

  if (error) return <Alerta titulo="No se pudo cargar la caja" {...error} />
  if (cargando || !datos) return <p className="caja__vacio">Cargando la caja de {formatearFecha(fecha)}…</p>

  const { totales, cierre, cerrado } = datos

  return (
    <>
      <div className="caja__indicadores">
        <Indicador
          cifra={formatearPrecio(totales.totalCobrado)}
          etiqueta="Cobrado"
          detalle={`${totales.cantidadPagos} ${totales.cantidadPagos === 1 ? 'pago vigente' : 'pagos vigentes'}`}
          icono="pagos"
        />
        <Indicador
          cifra={formatearPrecio(totales.efectivoEsperado)}
          etiqueta="Efectivo esperado"
          detalle="Solo pagos en efectivo"
          icono="caja"
        />
        <Indicador
          cifra={formatearPrecio(totales.descuentos)}
          etiqueta="Descuentos"
          detalle={`Sobre ${formatearPrecio(totales.importeOriginal)}`}
          icono="reportes"
        />
        <Indicador
          cifra={String(totales.cantidadAnulados)}
          etiqueta="Anulados"
          detalle={`Por ${formatearPrecio(totales.montoAnulado)}, fuera del total`}
          icono="alerta"
          tono={totales.cantidadAnulados > 0 ? 'error' : undefined}
        />
      </div>

      <div className="caja__cuerpo">
        <div className="caja__tablas">
          <TablaPorMetodo filas={totales.porMetodo} total={totales.totalCobrado} />
          <TablaPorTipo filas={totales.porTipo} totales={totales} />
          <TablaPagos pagos={totales.pagos} />
        </div>
        <Cierre
          idSede={idSede}
          fecha={fecha}
          token={token}
          totales={totales}
          cierre={cierre}
          cerrado={cerrado}
          administracion={administracion}
          alCerrar={() => setVersion((actual) => actual + 1)}
        />
      </div>
    </>
  )
}

function Indicador({ cifra, etiqueta, detalle, icono, tono }) {
  return (
    <div className="indicador">
      <div>
        <p className="indicador__cifra">{cifra}</p>
        <p className="indicador__etiqueta">{etiqueta}</p>
        {detalle && <p className="indicador__detalle">{detalle}</p>}
      </div>
      <span
        className={`indicador__icono${tono ? ` indicador__icono--${tono}` : ''}`}
        aria-hidden="true"
      >
        <Icono nombre={icono} tamano={18} />
      </span>
    </div>
  )
}

function TablaPorMetodo({ filas, total }) {
  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">Por método de pago</h2>
      {filas.length === 0 ? (
        <p className="caja__vacio">Sin pagos ese día.</p>
      ) : (
        <div className="listado__desplazable">
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Método</th>
                <th scope="col" className="caja__cifra">Pagos</th>
                <th scope="col" className="caja__cifra">Monto</th>
              </tr>
            </thead>
            <tbody>
              {filas.map((fila) => (
                <tr key={fila.metodo}>
                  <th scope="row">
                    <span className="metodo-pago">
                      <Icono nombre={iconoDeMetodoPago(fila.metodo)} tamano={16} />
                      {fila.etiqueta}
                    </span>
                  </th>
                  <td className="caja__cifra">{fila.cantidad}</td>
                  <td className="caja__cifra">{formatearPrecio(fila.monto)}</td>
                </tr>
              ))}
              <tr className="caja__pie-tabla">
                <td>Total</td>
                <td className="caja__cifra">
                  {filas.reduce((suma, fila) => suma + fila.cantidad, 0)}
                </td>
                <td className="caja__cifra">{formatearPrecio(total)}</td>
              </tr>
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

function TablaPorTipo({ filas, totales }) {
  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">Por concepto</h2>
      {filas.length === 0 ? (
        <p className="caja__vacio">Sin pagos ese día.</p>
      ) : (
        <div className="listado__desplazable">
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Concepto</th>
                <th scope="col" className="caja__cifra">Pagos</th>
                <th scope="col" className="caja__cifra">Importe</th>
                <th scope="col" className="caja__cifra">Descuento</th>
                <th scope="col" className="caja__cifra">Cobrado</th>
              </tr>
            </thead>
            <tbody>
              {filas.map((fila) => (
                <tr key={fila.tipo}>
                  <th scope="row">{fila.etiqueta}</th>
                  <td className="caja__cifra">{fila.cantidad}</td>
                  <td className="caja__cifra">{formatearPrecio(fila.importeOriginal)}</td>
                  <td className="caja__cifra">{formatearPrecio(fila.descuento)}</td>
                  <td className="caja__cifra">{formatearPrecio(fila.monto)}</td>
                </tr>
              ))}
              <tr className="caja__pie-tabla">
                <td>Total</td>
                <td className="caja__cifra">{totales.cantidadPagos}</td>
                <td className="caja__cifra">{formatearPrecio(totales.importeOriginal)}</td>
                <td className="caja__cifra">{formatearPrecio(totales.descuentos)}</td>
                <td className="caja__cifra">{formatearPrecio(totales.totalCobrado)}</td>
              </tr>
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

function TablaPagos({ pagos }) {
  if (pagos.length === 0) return null
  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">Pagos del día</h2>
      <div className="listado__desplazable">
        <table className="tabla">
          <thead>
            <tr>
              <th scope="col">Hora</th>
              <th scope="col">Concepto</th>
              <th scope="col">Método</th>
              <th scope="col" className="caja__cifra">Monto</th>
              <th scope="col">Estado</th>
            </tr>
          </thead>
          <tbody>
            {pagos.map((pago) => (
              <tr key={pago.id}>
                <td>{horaDe(pago.registradoEn)}</td>
                <td>
                  {pago.concepto}
                  {Number(pago.descuento) > 0 && pago.motivoDescuento && (
                    <span className="tabla__detalle">
                      {' '}
                      · descuento {formatearPrecio(pago.descuento)}: {pago.motivoDescuento}
                    </span>
                  )}
                  {precioCambiado(pago) && (
                    <span className="tabla__detalle"> · precio cambiado: {precioCambiado(pago).toLowerCase()}</span>
                  )}
                </td>
                <td>
                  <MetodoDelPago pago={pago} />
                </td>
                <td className="caja__cifra">{formatearPrecio(pago.monto)}</td>
                <td>
                  <span
                    className={`etiqueta ${pago.estado === 'ANULADO' ? 'etiqueta--error' : 'etiqueta--exito'}`}
                  >
                    {pago.estado === 'ANULADO' ? 'Anulado' : 'Registrado'}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}

function Cierre({ idSede, fecha, token, totales, cierre, cerrado, administracion, alCerrar }) {
  const idCampo = useId()
  const [contado, setContado] = useState('')
  const [observaciones, setObservaciones] = useState('')
  const [errorCampo, setErrorCampo] = useState(null)
  const [confirmando, setConfirmando] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const [error, setError] = useState(null)

  if (cerrado && cierre) {
    return (
      <section className="tarjeta cierre">
        <h2 className="tarjeta__titulo">Caja cerrada</h2>
        <p className="tarjeta__descripcion">
          {formatearFecha(cierre.fecha)}. Ya no admite pagos
          {administracion ? ' salvo a la administración' : ''}.
        </p>
        <Arqueo
          esperado={cierre.efectivoEsperado}
          contado={cierre.efectivoContado}
          diferencia={cierre.diferencia}
          total={cierre.totalCobrado}
        />
        {cierre.observaciones && <p>{cierre.observaciones}</p>}
        <p className="cierre__firmado">
          Cerrada por {cierre.cerradoPor} el {fechaHoraDe(cierre.cerradoEn)}.
        </p>
        <Descargas idCierre={cierre.id} sede={cierre.sede} fecha={cierre.fecha} token={token} />
      </section>
    )
  }

  const diferencia = diferenciaDe(contado, totales.efectivoEsperado)
  const descripcion = diferencia == null ? null : describirDiferencia(diferencia)

  function pedirConfirmacion(evento) {
    evento.preventDefault()
    const fallo = validarCierre(contado)
    setErrorCampo(fallo)
    if (fallo) return
    setConfirmando(true)
  }

  async function cerrar() {
    setOcupado(true)
    setError(null)
    try {
      await cerrarCaja(
        {
          idSede: Number(idSede),
          fecha,
          efectivoContado: Number(String(contado).replace(',', '.')),
          observaciones: observaciones.trim() || null,
        },
        token
      )
      setConfirmando(false)
      alCerrar()
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(false)
    }
  }

  return (
    <section className="tarjeta cierre">
      <h2 className="tarjeta__titulo">Cerrar la caja</h2>
      <p className="tarjeta__descripcion">
        Cuenta el efectivo y compáralo con lo esperado. El cierre no se reabre.
      </p>
      <form onSubmit={pedirConfirmacion} noValidate>
        <Arqueo esperado={totales.efectivoEsperado} total={totales.totalCobrado} />
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-contado`}>
            Efectivo contado (S/)
          </label>
          <input
            id={`${idCampo}-contado`}
            className="campo__control"
            type="number"
            inputMode="decimal"
            min="0"
            step="0.01"
            value={contado}
            aria-invalid={errorCampo ? 'true' : undefined}
            aria-describedby={errorCampo ? `${idCampo}-contado-error` : undefined}
            onChange={(evento) => {
              setContado(evento.target.value)
              setErrorCampo(null)
            }}
            disabled={confirmando}
          />
          {errorCampo && (
            <p className="campo__error" id={`${idCampo}-contado-error`}>
              {errorCampo}
            </p>
          )}
        </div>
        {descripcion && (
          <div className="cierre__diferencia">
            <span>Diferencia</span>
            <span className={`etiqueta ${descripcion.clase}`}>{descripcion.texto}</span>
          </div>
        )}
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-observaciones`}>
            Observaciones
          </label>
          <textarea
            id={`${idCampo}-observaciones`}
            className="campo__control"
            rows={3}
            maxLength={2000}
            value={observaciones}
            onChange={(evento) => setObservaciones(evento.target.value)}
            disabled={confirmando}
          />
          <p className="campo__ayuda">Opcional: qué explica la diferencia o qué queda pendiente.</p>
        </div>
        {error && <Alerta titulo="No se pudo cerrar la caja" {...error} />}
        {confirmando ? (
          <div className="cierre__confirmar" role="group" aria-label="Confirmar el cierre">
            <p>
              Vas a cerrar la caja del {formatearFecha(fecha)} con{' '}
              {formatearPrecio(contado)} contados
              {descripcion ? ` (${descripcion.texto.toLowerCase()})` : ''}. Después no se podrá
              registrar ni anular pagos de ese día.
            </p>
            <div className="cierre__acciones">
              <button aria-busy={ocupado || undefined} type="button" className="boton" onClick={cerrar} disabled={ocupado}>
                {ocupado ? 'Cerrando…' : 'Confirmar cierre'}
              </button>
              <button
                type="button"
                className="boton boton--secundario"
                onClick={() => setConfirmando(false)}
                disabled={ocupado}
              >
                Volver
              </button>
            </div>
          </div>
        ) : (
          <div className="cierre__acciones">
            <button type="submit" className="boton">
              <Icono nombre="candado" tamano={18} />
              Cerrar caja
            </button>
          </div>
        )}
      </form>
    </section>
  )
}

function Arqueo({ esperado, contado, diferencia, total }) {
  const descripcion = diferencia == null ? null : describirDiferencia(diferencia)
  return (
    <dl className="cierre__arqueo">
      <dt>Total cobrado</dt>
      <dd className="cierre__total">{formatearPrecio(total)}</dd>
      <dt>Efectivo esperado</dt>
      <dd>{formatearPrecio(esperado)}</dd>
      {contado != null && (
        <>
          <dt>Efectivo contado</dt>
          <dd>{formatearPrecio(contado)}</dd>
          <dt>Diferencia</dt>
          <dd>
            <span className={`etiqueta ${descripcion.clase}`}>{descripcion.texto}</span>
          </dd>
        </>
      )}
    </dl>
  )
}

function Descargas({ idCierre, sede, fecha, token }) {
  const [ocupado, setOcupado] = useState(null)
  const [error, setError] = useState(null)

  async function descargar(formato) {
    setOcupado(formato)
    setError(null)
    try {
      const contenido = await descargarCierre(idCierre, formato, token)
      entregarArchivo(contenido, `cierre-caja-${sede.codigo}-${fecha}.${formato}`, formato === 'pdf')
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setOcupado(null)
    }
  }

  return (
    <>
      {error && <Alerta titulo="No se pudo descargar" {...error} />}
      <div className="cierre__acciones">
        <button
          type="button"
          className="boton boton--secundario"
          onClick={() => descargar('pdf')}
          disabled={ocupado !== null}
        >
          <Icono nombre="documentos" tamano={18} />
          {ocupado === 'pdf' ? 'Abriendo…' : 'Abrir PDF'}
        </button>
        <button
          type="button"
          className="boton boton--secundario"
          onClick={() => descargar('csv')}
          disabled={ocupado !== null}
        >
          <Icono nombre="descargar" tamano={18} />
          {ocupado === 'csv' ? 'Descargando…' : 'Descargar CSV'}
        </button>
      </div>
    </>
  )
}

function Cierres({ idSede, token }) {
  const idCampo = useId()
  const hoy = hoyLocal()
  const [desde, setDesde] = useState(() => primerDiaDelMes(hoy))
  const [hasta, setHasta] = useState(hoy)
  const { datos, error, cargando } = useConsulta(
    (senal) => listarCierres({ idSede, desde, hasta }, token, senal),
    [idSede, desde, hasta, token],
    { activa: Boolean(desde && hasta && desde <= hasta), traducir: describirError }
  )
  const cierres = datos ?? []

  return (
    <section className="tarjeta">
      <h2 className="tarjeta__titulo">Cierres de la sede</h2>
      <div className="caja__herramientas">
        <span className="caja__fecha">
          <label htmlFor={`${idCampo}-desde`}>Desde</label>
          <input
            id={`${idCampo}-desde`}
            type="date"
            value={desde}
            max={hasta}
            onChange={(evento) => evento.target.value && setDesde(evento.target.value)}
          />
        </span>
        <span className="caja__fecha">
          <label htmlFor={`${idCampo}-hasta`}>Hasta</label>
          <input
            id={`${idCampo}-hasta`}
            type="date"
            value={hasta}
            min={desde}
            max={hoy}
            onChange={(evento) => evento.target.value && setHasta(evento.target.value)}
          />
        </span>
      </div>
      {error && <Alerta titulo="No se pudieron cargar los cierres" {...error} />}
      {!error && cargando && <p className="caja__vacio">Cargando los cierres…</p>}
      {!error && !cargando && cierres.length === 0 && (
        <p className="caja__vacio">Ningún cierre entre esas fechas.</p>
      )}
      {!error && !cargando && cierres.length > 0 && (
        <div className="listado__desplazable">
          <table className="tabla">
            <thead>
              <tr>
                <th scope="col">Fecha</th>
                <th scope="col" className="caja__cifra">Cobrado</th>
                <th scope="col" className="caja__cifra">Efectivo esperado</th>
                <th scope="col" className="caja__cifra">Contado</th>
                <th scope="col">Diferencia</th>
                <th scope="col">Cerrada por</th>
                <th scope="col">
                  <span className="solo-lectores">Descargas</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {cierres.map((fila) => {
                const descripcion = describirDiferencia(fila.diferencia)
                return (
                  <tr key={fila.id}>
                    <th scope="row">{formatearFecha(fila.fecha)}</th>
                    <td className="caja__cifra">{formatearPrecio(fila.totalCobrado)}</td>
                    <td className="caja__cifra">{formatearPrecio(fila.efectivoEsperado)}</td>
                    <td className="caja__cifra">{formatearPrecio(fila.efectivoContado)}</td>
                    <td>
                      <span className={`etiqueta ${descripcion.clase}`}>{descripcion.texto}</span>
                    </td>
                    <td>
                      {fila.cerradoPor}
                      <span className="tabla__detalle"> {fechaHoraDe(fila.cerradoEn)}</span>
                    </td>
                    <td>
                      <Descargas idCierre={fila.id} sede={fila.sede} fecha={fila.fecha} token={token} />
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
