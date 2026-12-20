import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAvisos } from '../../shared/avisos.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import Icono from '../../shared/Icono.jsx'
import { useAuth } from '../auth/useAuth.js'
import { esAdministrador, esCaja, puedeCobrar } from '../auth/roles.js'
import { formatearFechaHora } from '../citas/citas.js'
import { listarSedes } from '../pacientes/api.js'
import { listarProductos } from '../productos/api.js'
import { listarVentas } from './api.js'
import { describirError } from './errores.js'
import {
  claseDeEstado,
  etiquetaDeEstado,
  etiquetaDeMetodoPago,
  iconoDeMetodoPago,
  formatearPrecio,
  nombreDelComprador,
  productosVendibles,
} from './ventas.js'
import FormularioVenta from './FormularioVenta.jsx'
import './ventas.css'

const TAMANO_PAGINA = 20

/**
 * Ventas de productos por sede (RF-27, CU-21). Recepcion y Administracion
 * registran; Caja solo consulta (Fase 2, punto D). El detalle de cada venta,
 * con su pago y la anulacion, esta en su propia pantalla.
 */
export default function PaginaVentas() {
  const { usuario, token } = useAuth()
  const navegar = useNavigate()
  const { avisar } = useAvisos()
  const gestiona = puedeCobrar(usuario)
  const consulta = gestiona || esCaja(usuario)
  const administra = esAdministrador(usuario)

  // «Vender productos» de una receta (decision del 2026-12-10): llega la venta
  // ya armada, con la sede de la cita, el paciente y los productos recetados.
  const { state: estado } = useLocation()
  const desdeReceta = estado?.ventaDeReceta ?? null
  const [idSedeElegida, setIdSede] = useState(
    desdeReceta?.idSede != null ? desdeReceta.idSede : undefined
  )
  const [mostrarFormulario, setMostrarFormulario] = useState(desdeReceta != null)
  const [pagina, setPagina] = useState(0)

  // El Administrador no figura en usuario_sede: elige entre todas (ADR-055, ADR-071).
  const consultaSedes = useConsulta((senal) => listarSedes(token, senal), [token], {
    activa: administra,
    traducir: describirError,
  })
  const sedes = administra ? (consultaSedes.datos ?? []) : usuario.sedes
  const idSede = idSedeElegida === undefined ? (sedes[0]?.id ?? '') : idSedeElegida
  const sedeActual = sedes.find((sede) => String(sede.id) === String(idSede))

  const ventas = useConsulta(
    (senal) => listarVentas({ idSede, pagina, tamano: TAMANO_PAGINA }, token, senal),
    [idSede, pagina, token],
    { activa: consulta && Boolean(idSede), traducir: describirError }
  )
  const productos = useConsulta((senal) => listarProductos({}, token, senal), [token], {
    activa: gestiona,
    traducir: describirError,
  })

  if (!consulta) {
    return (
      <div className="pagina ventas">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Ventas</h1>
        </header>
        <p className="ventas__vacio">Tu usuario no tiene acceso a las ventas.</p>
      </div>
    )
  }

  const filas = ventas.datos?.contenido ?? []

  return (
    <div className="pagina ventas">
      <header className="ventas__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Ventas</h1>
          <p className="pagina__subtitulo">
            {sedeActual ? `Sede ${sedeActual.nombre}. ` : ''}
            Productos vendidos con su pago. Cada venta descuenta el stock de la sede al registrarla.
          </p>
        </div>
        {gestiona && (
          <div className="pagina__acciones">
            <button
              type="button"
              className="boton"
              disabled={!idSede}
              onClick={() => setMostrarFormulario((visible) => !visible)}
            >
              <Icono nombre="mas" />
              Nueva venta
            </button>
          </div>
        )}
      </header>

      <div className="ventas__herramientas">
        <select
          className="selector"
          aria-label="Sede"
          value={idSede}
          onChange={(evento) => {
            setIdSede(evento.target.value)
            setPagina(0)
            setMostrarFormulario(false)
          }}
        >
          <option value="">Elige una sede</option>
          {sedes.map((sede) => (
            <option key={sede.id} value={sede.id}>
              {sede.codigo} · {sede.nombre}
            </option>
          ))}
        </select>
        {ventas.datos && (
          <span className="ventas__recuento">
            {ventas.datos.totalElementos} {ventas.datos.totalElementos === 1 ? 'venta' : 'ventas'}
          </span>
        )}
      </div>

      {consultaSedes.error && <Alerta titulo="No se pudieron cargar las sedes" {...consultaSedes.error} />}
      {productos.error && <Alerta titulo="No se pudo cargar el catálogo" {...productos.error} />}

      {mostrarFormulario && idSede && (
        <FormularioVenta
          descripcion={
            desdeReceta
              ? 'Con los productos de la receta. Ajusta las cantidades si el paciente no lleva todo.'
              : null
          }
          idSede={idSede}
          inicial={desdeReceta}
          productos={productosVendibles(productos.datos)}
          token={token}
          onRegistrada={(venta) => {
            avisar('Venta registrada')
            navegar(`/ventas/${venta.id}`)
          }}
          onCancelar={() => setMostrarFormulario(false)}
        />
      )}

      <section className="tarjeta listado ventas__seccion">
        <h2 className="tarjeta__titulo">Ventas de la sede</h2>
        {ventas.error && <Alerta titulo="No se pudieron cargar las ventas" {...ventas.error} />}
        {!ventas.error && !idSede && <p className="ventas__vacio">Elige una sede.</p>}
        {!ventas.error && idSede && ventas.cargando && <p className="ventas__vacio">Cargando las ventas…</p>}
        {!ventas.error && idSede && !ventas.cargando && filas.length === 0 && (
          <p className="ventas__vacio">Todavía no hay ventas en esta sede.</p>
        )}
        {!ventas.error && filas.length > 0 && (
          <>
            <div className="listado__desplazable">
              <table className="tabla">
                <thead>
                  <tr>
                    <th scope="col">Fecha</th>
                    <th scope="col">Comprador</th>
                    <th scope="col">Productos</th>
                    <th scope="col">Total</th>
                    <th scope="col">Método</th>
                    <th scope="col">Estado</th>
                    <th scope="col">Quién</th>
                  </tr>
                </thead>
                <tbody>
                  {filas.map((venta) => (
                    <tr key={venta.id}>
                      <td>{formatearFechaHora(venta.registradoEn)}</td>
                      <th scope="row">
                        <Link className="tabla__nombre" to={`/ventas/${venta.id}`}>
                          {nombreDelComprador(venta.paciente)}
                        </Link>
                        {venta.paciente?.codigo ? (
                          <span className="tabla__insignia">{venta.paciente.codigo}</span>
                        ) : null}
                      </th>
                      <td>{venta.cantidadProductos}</td>
                      <td className="ventas__importe">{formatearPrecio(venta.total)}</td>
                      <td>
                        <span className="metodo-pago">
                          <Icono nombre={iconoDeMetodoPago(venta.metodoPago)} tamano={16} />
                          {etiquetaDeMetodoPago(venta.metodoPago)}
                        </span>
                      </td>
                      <td>
                        <span className={`etiqueta ${claseDeEstado(venta.estado)}`}>
                          {etiquetaDeEstado(venta.estado)}
                        </span>
                      </td>
                      <td>{venta.registradoPor}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="ventas__paginacion">
              <span>
                Página {ventas.datos.pagina + 1} de {Math.max(1, ventas.datos.totalPaginas)}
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
                disabled={ventas.datos.pagina + 1 >= ventas.datos.totalPaginas}
                onClick={() => setPagina((actual) => actual + 1)}
              >
                Siguiente
              </button>
            </div>
          </>
        )}
      </section>
    </div>
  )
}
