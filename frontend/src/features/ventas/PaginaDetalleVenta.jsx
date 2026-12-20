import { useId, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { puedeCobrar } from '../auth/roles.js'
import { formatearFechaHora } from '../citas/citas.js'
import { anularVenta, consultarVenta } from './api.js'
import { describirError } from './errores.js'
import {
  claseDeEstado,
  etiquetaDeEstado,
  etiquetaDeMetodoPago,
  iconoDeMetodoPago,
  formatearPrecio,
  nombreDelComprador,
} from './ventas.js'
import './ventas.css'
import { documentoDe } from '../pacientes/datosPaciente.js'

const ROL_ADMINISTRADOR = 'ADMINISTRADOR'
const MAX_MOTIVO = 2000

/**
 * Una venta con sus lineas a precio congelado y su pago. Recepcion y
 * Administracion la anulan con motivo: el pago queda Anulado y el stock
 * vuelve a la sede; nada se elimina.
 */
export default function PaginaDetalleVenta() {
  const { id } = useParams()
  const { usuario, token } = useAuth()
  const gestiona = puedeCobrar(usuario)
  const venta = useConsulta(
    (senal) => consultarVenta(id, token, senal),
    [id, token],
    {
      traducir: describirError,
    }
  )

  if (venta.error) {
    return (
      <div className="pagina ventas">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Venta</h1>
        </header>
        <Alerta titulo="No se pudo cargar la venta" {...venta.error} />
        <p>
          <Link to="/ventas">Volver a Ventas</Link>
        </p>
      </div>
    )
  }
  if (venta.cargando || !venta.datos) {
    return (
      <div className="pagina ventas">
        <p className="ventas__vacio">Cargando la venta…</p>
      </div>
    )
  }

  const datos = venta.datos
  const anulada = datos.estado === 'ANULADO'

  return (
    <div className="pagina ventas">
      <header className="ventas__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Venta {datos.id}</h1>
          <p className="pagina__subtitulo">
            Sede {datos.sede.nombre} · {formatearFechaHora(datos.registradoEn)}{' '}
            · registrada por {datos.registradoPor}
          </p>
        </div>
        <div className="pagina__acciones">
          <span className={`etiqueta ${claseDeEstado(datos.estado)}`}>
            {etiquetaDeEstado(datos.estado)}
          </span>
          {/* El registro de auditoria es solo del Administrador (ADR-109). */}
          {usuario.roles.includes(ROL_ADMINISTRADOR) && (
            <Link
              className="boton boton--fantasma"
              to={`/auditoria?tipoRecurso=VENTA&idRecurso=${datos.id}`}
            >
              Ver en auditoría
            </Link>
          )}
          <Link className="boton boton--secundario" to="/ventas">
            Volver a Ventas
          </Link>
        </div>
      </header>

      <div className="ventas__detalle">
        <section className="tarjeta">
          <h2 className="tarjeta__titulo">Comprador</h2>
          {datos.paciente ? (
            <dl className="lista-datos">
              <Dato etiqueta="Paciente">
                <Link to={`/pacientes/${datos.paciente.id}`}>
                  {nombreDelComprador(datos.paciente)}
                </Link>
              </Dato>
              <Dato etiqueta="Código">{datos.paciente.codigo}</Dato>
              {datos.paciente.dni && (
                <Dato etiqueta="Documento">{documentoDe(datos.paciente)}</Dato>
              )}
            </dl>
          ) : (
            <p className="tarjeta__descripcion">
              Compra sin ficha de paciente.
            </p>
          )}
        </section>

        <section className="tarjeta">
          <h2 className="tarjeta__titulo">Pago</h2>
          <dl className="lista-datos">
            <Dato etiqueta="Método">
              <span className="metodo-pago">
                <Icono nombre={iconoDeMetodoPago(datos.pago.metodo)} tamano={16} />
                {etiquetaDeMetodoPago(datos.pago.metodo)}
              </span>
            </Dato>
            <Dato etiqueta="Monto">{formatearPrecio(datos.pago.monto)}</Dato>
            <Dato etiqueta="Estado">
              <span className={`etiqueta ${claseDeEstado(datos.pago.estado)}`}>
                {datos.pago.estado === 'ANULADO' ? 'Anulado' : 'Registrado'}
              </span>
            </Dato>
            {anulada && (
              <>
                <Dato etiqueta="Anulado por">
                  {datos.pago.anuladoPor} ·{' '}
                  {formatearFechaHora(datos.pago.anuladoEn)}
                </Dato>
                <Dato etiqueta="Motivo">{datos.pago.motivoAnulacion}</Dato>
              </>
            )}
          </dl>
        </section>

        <section className="tarjeta listado ventas__detalle--completo">
          <h2 className="tarjeta__titulo">Productos</h2>
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Producto</th>
                  <th scope="col">Cantidad</th>
                  <th scope="col">Precio unitario</th>
                  <th scope="col">Importe</th>
                </tr>
              </thead>
              <tbody>
                {datos.lineas.map((linea) => (
                  <tr key={linea.producto.id}>
                    <th scope="row">{linea.producto.nombre}</th>
                    <td>
                      {linea.cantidad} {linea.producto.unidad}
                    </td>
                    <td className="ventas__importe">
                      {formatearPrecio(linea.precioUnitario)}
                    </td>
                    <td className="ventas__importe">
                      {formatearPrecio(linea.importe)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="ventas__total">
            <span>Total</span>
            <span className="ventas__total-cifra">
              {formatearPrecio(datos.total)}
            </span>
          </div>
        </section>

        {gestiona && !anulada && (
          <FormularioAnulacion
            idVenta={datos.id}
            token={token}
            onAnulada={(actualizada) => venta.actualizar(actualizada)}
          />
        )}
      </div>
    </div>
  )
}

function Dato({ etiqueta, children }) {
  return (
    <div>
      <dt>{etiqueta}</dt>
      <dd>{children}</dd>
    </div>
  )
}

function FormularioAnulacion({ idVenta, token, onAnulada }) {
  const [abierto, setAbierto] = useState(false)
  const [motivo, setMotivo] = useState('')
  const [errorMotivo, setErrorMotivo] = useState(null)
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idCampo = useId()

  async function alEnviar(evento) {
    evento.preventDefault()
    if (motivo.trim() === '') {
      setErrorMotivo('Indica el motivo de la anulación.')
      return
    }
    setErrorMotivo(null)
    setError(null)
    setEnviando(true)
    try {
      onAnulada(await anularVenta(idVenta, motivo.trim(), token))
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <section className="tarjeta ventas__detalle--completo">
      <h2 className="tarjeta__titulo">Anular la venta</h2>
      <p className="tarjeta__descripcion">
        El pago queda anulado con tu nombre y el motivo, y los productos vuelven
        al stock de la sede. No se elimina nada.
      </p>
      {!abierto ? (
        <div className="ventas__pie-formulario">
          <button
            type="button"
            className="boton boton--secundario"
            onClick={() => setAbierto(true)}
          >
            Anular venta
          </button>
        </div>
      ) : (
        <form className="ventas__anulacion" onSubmit={alEnviar} noValidate>
          {error && <Alerta titulo="No se pudo anular" {...error} />}
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
              Motivo de la anulación
            </label>
            <textarea
              id={`${idCampo}-motivo`}
              className="campo__control"
              rows={3}
              maxLength={MAX_MOTIVO}
              value={motivo}
              disabled={enviando}
              aria-invalid={errorMotivo ? true : undefined}
              onChange={(evento) => {
                setMotivo(evento.target.value)
                setErrorMotivo(null)
              }}
            />
            {errorMotivo && <p className="campo__error">{errorMotivo}</p>}
          </div>
          <div className="ventas__pie-formulario">
            <button
              type="button"
              className="boton boton--secundario"
              disabled={enviando}
              onClick={() => setAbierto(false)}
            >
              Cancelar
            </button>
            <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
              {enviando ? 'Anulando…' : 'Confirmar anulación'}
            </button>
          </div>
        </form>
      )}
    </section>
  )
}
