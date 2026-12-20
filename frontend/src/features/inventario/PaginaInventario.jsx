import { useId, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { pluralDe } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import {
  esAdministracion,
  esAdministrador as esAdministradorGeneral,
} from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { formatearFechaHora } from '../citas/citas.js'
import { listarSedes } from '../pacientes/api.js'
import { listarProductos } from '../productos/api.js'
import {
  listarExistencias,
  listarMovimientos,
  registrarMovimiento,
  trasladar,
} from './api.js'
import { describirError } from './errores.js'
import {
  MOVIMIENTO_VACIO,
  TIPOS_HISTORIAL,
  TIPOS_MANUALES,
  TRASLADO_VACIO,
  claseDeTipoMovimiento,
  etiquetaDeTipoMovimiento,
  formatearCantidadConSigno,
  movimientoParaApi,
  sinElCampo,
  trasladoParaApi,
  validarMovimiento,
  validarTraslado,
} from './inventario.js'
import './inventario.css'

const TAMANO_HISTORIAL = 20
const FORMULARIO_MOVIMIENTO = 'movimiento'
const FORMULARIO_TRASLADO = 'traslado'

/**
 * Inventario de una sede (RF-26; CU-20; ADR-102): existencias con su minimo
 * (RB-29, RB-30), formularios de entrada, salida, ajuste y traslado (RB-29),
 * y el historial de movimientos. Solo lo gestiona el Administrador: el
 * cliente pidio que Recepcion no vea el inventario (reunion del 2026-09-04);
 * el backend es quien lo exige. El consumo por atencion aparece en el
 * historial pero no se registra aqui.
 */
export default function PaginaInventario() {
  const { usuario, token } = useAuth()
  // El Jefe de área lleva el inventario de su sede (ADR-123).
  const esAdministrador = esAdministracion(usuario)
  const esGeneral = esAdministradorGeneral(usuario)

  const [idSedeElegida, setIdSede] = useState(undefined)
  const [formulario, setFormulario] = useState(null)
  const [pagina, setPagina] = useState(0)
  // Desde la ficha de un producto se llega con su historial ya acotado.
  const [parametros] = useSearchParams()
  const [filtroProducto, setFiltroProducto] = useState(
    parametros.get('idProducto') ?? ''
  )
  const [filtroTipo, setFiltroTipo] = useState('')

  // El Administrador no figura en usuario_sede: elige entre todas (ADR-055, ADR-071).
  const consultaSedes = useConsulta(
    (senal) => listarSedes(token, senal),
    [token],
    {
      activa: esAdministrador,
      traducir: describirError,
    }
  )
  // Todas son destino de un traslado; el Jefe de área solo opera en las suyas.
  const todasLasSedes = consultaSedes.datos ?? []
  const sedes = esGeneral
    ? todasLasSedes
    : todasLasSedes.filter((sede) => usuario.sedes.some((suya) => suya.id === sede.id))
  const idSede =
    idSedeElegida === undefined ? (sedes[0]?.id ?? '') : idSedeElegida
  const sedeActual = sedes.find((sede) => String(sede.id) === String(idSede))

  const existencias = useConsulta(
    (senal) => listarExistencias(idSede, token, senal),
    [idSede, token],
    {
      activa: esAdministrador && Boolean(idSede),
      traducir: describirError,
    }
  )
  const historial = useConsulta(
    (senal) =>
      listarMovimientos(
        {
          idSede,
          idProducto: filtroProducto,
          tipo: filtroTipo,
          pagina,
          tamano: TAMANO_HISTORIAL,
        },
        token,
        senal
      ),
    [idSede, filtroProducto, filtroTipo, pagina, token],
    { activa: esAdministrador && Boolean(idSede), traducir: describirError }
  )
  const productos = useConsulta(
    (senal) => listarProductos({}, token, senal),
    [token],
    {
      activa: esAdministrador,
      traducir: describirError,
    }
  )

  function alRegistrar() {
    setFormulario(null)
    existencias.recargar()
    setPagina(0)
    historial.recargar()
  }

  if (!esAdministrador) {
    return (
      <div className="pagina inventario">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Inventario</h1>
        </header>
        <p className="inventario__vacio">
          Tu usuario no tiene acceso al inventario.
        </p>
      </div>
    )
  }

  const filas = existencias.datos ?? []
  const bajoMinimo = filas.filter((fila) => fila.bajoMinimo).length

  return (
    <div className="pagina inventario">
      <header className="inventario__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Inventario</h1>
          <p className="pagina__subtitulo">
            {sedeActual ? `Sede ${sedeActual.nombre}. ` : ''}
            Las existencias cambian solo con movimientos; la atención descuenta
            sus insumos sola.
          </p>
        </div>
        <div className="pagina__acciones">
          <button
            type="button"
            className="boton boton--secundario"
            disabled={!idSede}
            onClick={() =>
              setFormulario(
                formulario === FORMULARIO_TRASLADO ? null : FORMULARIO_TRASLADO
              )
            }
          >
            Trasladar
          </button>
          <button
            type="button"
            className="boton"
            disabled={!idSede}
            onClick={() =>
              setFormulario(
                formulario === FORMULARIO_MOVIMIENTO
                  ? null
                  : FORMULARIO_MOVIMIENTO
              )
            }
          >
            <Icono nombre="mas" />
            Registrar movimiento
          </button>
        </div>
      </header>

      <div className="inventario__herramientas">
        <select
          className="selector"
          aria-label="Sede"
          value={idSede}
          onChange={(evento) => {
            setIdSede(evento.target.value)
            setPagina(0)
            setFormulario(null)
          }}
        >
          <option value="">Elige una sede</option>
          {sedes.map((sede) => (
            <option key={sede.id} value={sede.id}>
              {sede.codigo} · {sede.nombre}
            </option>
          ))}
        </select>
        {existencias.datos && (
          <span className="inventario__recuento">
            {filas.length} {filas.length === 1 ? 'producto' : 'productos'}
            {bajoMinimo > 0 ? ` · ${bajoMinimo} bajo mínimo` : ''}
          </span>
        )}
      </div>

      {consultaSedes.error && (
        <Alerta
          titulo="No se pudieron cargar las sedes"
          {...consultaSedes.error}
        />
      )}
      {productos.error && (
        <Alerta titulo="No se pudo cargar el catálogo" {...productos.error} />
      )}

      {formulario === FORMULARIO_MOVIMIENTO && idSede && (
        <FormularioMovimiento
          idSede={idSede}
          productos={productos.datos ?? []}
          token={token}
          onRegistrado={alRegistrar}
          onCancelar={() => setFormulario(null)}
        />
      )}
      {formulario === FORMULARIO_TRASLADO && idSede && (
        <FormularioTraslado
          idSedeOrigen={idSede}
          sedes={todasLasSedes}
          productos={productos.datos ?? []}
          token={token}
          onRegistrado={alRegistrar}
          onCancelar={() => setFormulario(null)}
        />
      )}

      <section className="tarjeta listado inventario__seccion">
        <h2 className="tarjeta__titulo">Existencias</h2>
        {existencias.error && (
          <Alerta titulo="No se pudo cargar" {...existencias.error} />
        )}
        {!existencias.error && !idSede && (
          <p className="inventario__vacio">Elige una sede.</p>
        )}
        {!existencias.error && idSede && existencias.cargando && (
          <p className="inventario__vacio">Cargando las existencias…</p>
        )}
        {!existencias.error &&
          idSede &&
          !existencias.cargando &&
          filas.length === 0 && (
            <p className="inventario__vacio">
              No hay productos activos. El Administrador los da de alta en{' '}
              <Link to="/productos">Productos</Link>.
            </p>
          )}
        {!existencias.error && filas.length > 0 && (
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Producto</th>
                  <th scope="col">Existencia</th>
                  <th scope="col">Mínimo</th>
                  <th scope="col">Estado</th>
                </tr>
              </thead>
              <tbody>
                {filas.map((fila) => (
                  <tr
                    key={fila.producto.id}
                    className={
                      fila.bajoMinimo || fila.cantidad < 0
                        ? 'inventario__fila--atencion'
                        : undefined
                    }
                  >
                    <th scope="row">
                      <Link
                        className="tabla__persona"
                        to={`/productos/${fila.producto.id}`}
                      >
                        <span className="tabla__nombre">
                          {fila.producto.nombre}
                        </span>
                      </Link>
                    </th>
                    <td
                      className={
                        fila.cantidad < 0 ? 'inventario__negativo' : undefined
                      }
                    >
                      {fila.cantidad}{' '}
                      {pluralDe(fila.producto.unidad, fila.cantidad)}
                    </td>
                    <td>{fila.stockMinimo}</td>
                    <td>
                      {fila.cantidad < 0 ? (
                        <span className="etiqueta etiqueta--error">
                          En negativo
                        </span>
                      ) : fila.bajoMinimo ? (
                        <span className="etiqueta etiqueta--aviso">
                          Bajo mínimo
                        </span>
                      ) : (
                        <span className="etiqueta etiqueta--exito">
                          Suficiente
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {idSede && (
        <section className="tarjeta listado inventario__seccion">
          <div className="inventario__cabecera-seccion">
            <h2 className="tarjeta__titulo">Movimientos</h2>
            <div className="inventario__filtros">
              <select
                className="selector"
                aria-label="Filtrar por producto"
                value={filtroProducto}
                onChange={(evento) => {
                  setFiltroProducto(evento.target.value)
                  setPagina(0)
                }}
              >
                <option value="">Todos los productos</option>
                {(productos.datos ?? []).map((producto) => (
                  <option key={producto.id} value={producto.id}>
                    {producto.nombre}
                  </option>
                ))}
              </select>
              <select
                className="selector"
                aria-label="Filtrar por tipo"
                value={filtroTipo}
                onChange={(evento) => {
                  setFiltroTipo(evento.target.value)
                  setPagina(0)
                }}
              >
                <option value="">Todos los tipos</option>
                {TIPOS_HISTORIAL.map((tipo) => (
                  <option key={tipo} value={tipo}>
                    {etiquetaDeTipoMovimiento(tipo)}
                  </option>
                ))}
              </select>
            </div>
          </div>
          {historial.error && (
            <Alerta
              titulo="No se pudo cargar el historial"
              {...historial.error}
            />
          )}
          {!historial.error && historial.cargando && (
            <p className="inventario__vacio">Cargando…</p>
          )}
          {!historial.error &&
            !historial.cargando &&
            (historial.datos?.contenido ?? []).length === 0 && (
              <p className="inventario__vacio">
                {filtroProducto || filtroTipo
                  ? 'No hay movimientos con estos filtros.'
                  : 'Todavía no hay movimientos en esta sede.'}
              </p>
            )}
          {!historial.error &&
            (historial.datos?.contenido ?? []).length > 0 && (
              <>
                <div className="listado__desplazable">
                  <table className="tabla">
                    <thead>
                      <tr>
                        <th scope="col">Fecha</th>
                        <th scope="col">Producto</th>
                        <th scope="col">Tipo</th>
                        <th scope="col">Cantidad</th>
                        <th scope="col">Quedan</th>
                        <th scope="col">Motivo</th>
                        <th scope="col">Quién</th>
                      </tr>
                    </thead>
                    <tbody>
                      {historial.datos.contenido.map((movimiento) => (
                        <tr key={movimiento.id}>
                          <td>{formatearFechaHora(movimiento.registradoEn)}</td>
                          <th scope="row">{movimiento.producto.nombre}</th>
                          <td>
                            <span
                              className={`etiqueta ${claseDeTipoMovimiento(movimiento.tipo)}`}
                            >
                              {etiquetaDeTipoMovimiento(movimiento.tipo)}
                            </span>
                            {movimiento.sedeContraparte
                              ? ` · ${movimiento.sedeContraparte.nombre}`
                              : ''}
                          </td>
                          <td>
                            {formatearCantidadConSigno(movimiento.cantidad)}
                          </td>
                          <td
                            className={
                              movimiento.cantidadResultante < 0
                                ? 'inventario__negativo'
                                : undefined
                            }
                          >
                            {movimiento.cantidadResultante}
                          </td>
                          <td>
                            {movimiento.idCita ? (
                              <Link to={`/citas/${movimiento.idCita}`}>
                                {movimiento.motivo}
                              </Link>
                            ) : movimiento.idVenta ? (
                              <Link to={`/ventas/${movimiento.idVenta}`}>
                                {movimiento.motivo}
                              </Link>
                            ) : (
                              movimiento.motivo
                            )}
                          </td>
                          <td>{movimiento.registradoPor}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                <div className="inventario__paginacion">
                  <span>
                    Página {historial.datos.pagina + 1} de{' '}
                    {Math.max(1, historial.datos.totalPaginas)}
                  </span>
                  <button
                    type="button"
                    className="boton boton--fantasma"
                    disabled={pagina === 0}
                    onClick={() => setPagina((actual) => actual - 1)}
                  >
                    Anterior
                  </button>
                  <button
                    type="button"
                    className="boton boton--fantasma"
                    disabled={
                      historial.datos.pagina + 1 >= historial.datos.totalPaginas
                    }
                    onClick={() => setPagina((actual) => actual + 1)}
                  >
                    Siguiente
                  </button>
                </div>
              </>
            )}
        </section>
      )}
    </div>
  )
}

function FormularioMovimiento({
  idSede,
  productos,
  token,
  onRegistrado,
  onCancelar,
}) {
  const [datos, setDatos] = useState(MOVIMIENTO_VACIO)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idCampo = useId()
  const esAjuste = datos.tipo === 'AJUSTE'

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarMovimiento(datos)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return
    setError(null)
    setEnviando(true)
    try {
      await registrarMovimiento(movimientoParaApi(datos, idSede), token)
      onRegistrado()
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form
      className="tarjeta inventario__formulario"
      onSubmit={alEnviar}
      noValidate
    >
      <h2 className="tarjeta__titulo">Registrar movimiento</h2>
      {error && <Alerta titulo="No se pudo registrar" {...error} />}
      <div className="inventario__campos">
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-tipo`}>
            Tipo
          </label>
          <select
            id={`${idCampo}-tipo`}
            className="campo__control"
            value={datos.tipo}
            disabled={enviando}
            onChange={(evento) => cambiar('tipo', evento.target.value)}
          >
            {TIPOS_MANUALES.map((tipo) => (
              <option key={tipo.valor} value={tipo.valor}>
                {tipo.etiqueta}
              </option>
            ))}
          </select>
        </div>
        <CampoProducto
          id={`${idCampo}-producto`}
          productos={productos}
          valor={datos.idProducto}
          error={errores.idProducto}
          disabled={enviando}
          alCambiar={(valor) => cambiar('idProducto', valor)}
        />
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-cantidad`}>
            {esAjuste ? 'Cantidad real contada' : 'Cantidad'}
          </label>
          <input
            id={`${idCampo}-cantidad`}
            className="campo__control"
            type="number"
            min={esAjuste ? 0 : 1}
            step={1}
            value={datos.cantidad}
            disabled={enviando}
            aria-invalid={errores.cantidad ? true : undefined}
            onChange={(evento) => cambiar('cantidad', evento.target.value)}
          />
          {errores.cantidad ? (
            <p className="campo__error">{errores.cantidad}</p>
          ) : (
            <p className="campo__ayuda">
              {esAjuste
                ? 'Lo que hay en el estante; el sistema registra la diferencia.'
                : 'Entera.'}
            </p>
          )}
        </div>
        <div className="campo inventario__campo--ancho">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
            Motivo
          </label>
          <input
            id={`${idCampo}-motivo`}
            className="campo__control"
            type="text"
            maxLength={2000}
            value={datos.motivo}
            disabled={enviando}
            aria-invalid={errores.motivo ? true : undefined}
            onChange={(evento) => cambiar('motivo', evento.target.value)}
          />
          {errores.motivo && <p className="campo__error">{errores.motivo}</p>}
        </div>
      </div>
      <div className="inventario__pie-formulario">
        <button
          type="button"
          className="boton boton--secundario"
          disabled={enviando}
          onClick={onCancelar}
        >
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Registrando…' : 'Registrar'}
        </button>
      </div>
    </form>
  )
}

function FormularioTraslado({
  idSedeOrigen,
  sedes,
  productos,
  token,
  onRegistrado,
  onCancelar,
}) {
  const [datos, setDatos] = useState(TRASLADO_VACIO)
  const [errores, setErrores] = useState({})
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const idCampo = useId()
  const destinos = sedes.filter(
    (sede) => String(sede.id) !== String(idSedeOrigen)
  )

  function cambiar(clave, valor) {
    setDatos((previos) => ({ ...previos, [clave]: valor }))
    setErrores((previos) => sinElCampo(previos, clave))
  }

  async function alEnviar(evento) {
    evento.preventDefault()
    const problemas = validarTraslado(datos, idSedeOrigen)
    setErrores(problemas)
    if (Object.keys(problemas).length > 0) return
    setError(null)
    setEnviando(true)
    try {
      await trasladar(trasladoParaApi(datos, idSedeOrigen), token)
      onRegistrado()
    } catch (causa) {
      setError(describirError(causa))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form
      className="tarjeta inventario__formulario"
      onSubmit={alEnviar}
      noValidate
    >
      <h2 className="tarjeta__titulo">Trasladar a otra sede</h2>
      <p className="tarjeta__descripcion">
        Resta en esta sede y suma en la de destino, en una sola operación.
      </p>
      {error && <Alerta titulo="No se pudo trasladar" {...error} />}
      <div className="inventario__campos">
        <CampoProducto
          id={`${idCampo}-producto`}
          productos={productos}
          valor={datos.idProducto}
          error={errores.idProducto}
          disabled={enviando}
          alCambiar={(valor) => cambiar('idProducto', valor)}
        />
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-destino`}>
            Sede de destino
          </label>
          <select
            id={`${idCampo}-destino`}
            className="campo__control"
            value={datos.idSedeDestino}
            disabled={enviando}
            aria-invalid={errores.idSedeDestino ? true : undefined}
            onChange={(evento) => cambiar('idSedeDestino', evento.target.value)}
          >
            <option value="">Elige una sede</option>
            {destinos.map((sede) => (
              <option key={sede.id} value={sede.id}>
                {sede.codigo} · {sede.nombre}
              </option>
            ))}
          </select>
          {errores.idSedeDestino && (
            <p className="campo__error">{errores.idSedeDestino}</p>
          )}
        </div>
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-cantidad`}>
            Cantidad
          </label>
          <input
            id={`${idCampo}-cantidad`}
            className="campo__control"
            type="number"
            min={1}
            step={1}
            value={datos.cantidad}
            disabled={enviando}
            aria-invalid={errores.cantidad ? true : undefined}
            onChange={(evento) => cambiar('cantidad', evento.target.value)}
          />
          {errores.cantidad && (
            <p className="campo__error">{errores.cantidad}</p>
          )}
        </div>
        <div className="campo inventario__campo--ancho">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-motivo`}>
            Motivo
          </label>
          <input
            id={`${idCampo}-motivo`}
            className="campo__control"
            type="text"
            maxLength={2000}
            value={datos.motivo}
            disabled={enviando}
            aria-invalid={errores.motivo ? true : undefined}
            onChange={(evento) => cambiar('motivo', evento.target.value)}
          />
          {errores.motivo && <p className="campo__error">{errores.motivo}</p>}
        </div>
      </div>
      <div className="inventario__pie-formulario">
        <button
          type="button"
          className="boton boton--secundario"
          disabled={enviando}
          onClick={onCancelar}
        >
          Cancelar
        </button>
        <button aria-busy={enviando || undefined} type="submit" className="boton" disabled={enviando}>
          {enviando ? 'Trasladando…' : 'Trasladar'}
        </button>
      </div>
    </form>
  )
}

function CampoProducto({ id, productos, valor, error, disabled, alCambiar }) {
  return (
    <div className="campo">
      <label className="campo__etiqueta" htmlFor={id}>
        Producto
      </label>
      <select
        id={id}
        className="campo__control"
        value={valor}
        disabled={disabled}
        aria-invalid={error ? true : undefined}
        onChange={(evento) => alCambiar(evento.target.value)}
      >
        <option value="">Elige un producto</option>
        {productos.map((producto) => (
          <option key={producto.id} value={producto.id}>
            {producto.nombre} ({producto.unidad})
          </option>
        ))}
      </select>
      {error && <p className="campo__error">{error}</p>}
    </div>
  )
}
