import { useId, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { coincide, ordenarPorNombreYActivo } from '../../lib/texto.js'
import { useConsulta } from '../../lib/useConsulta.js'
import Alerta from '../../shared/Alerta.jsx'
import EsqueletoListado from '../../shared/EsqueletoListado.jsx'
import EstadoVacio from '../../shared/EstadoVacio.jsx'
import Icono from '../../shared/Icono.jsx'
import {
  esAdministracion,
  esAdministrador as esAdministradorGeneral,
} from '../auth/roles.js'
import { useAuth } from '../auth/useAuth.js'
import { listarProductos } from './api.js'
import { etiquetaDeUso, formatearPrecio } from './datosProducto.js'
import { describirError } from './errores.js'
import './productos.css'


/**
 * Catalogo de productos (RF-26; CU-20). Solo el Administrador lo gestiona
 * (RB-17); el backend es quien lo exige de verdad. Los inactivos se muestran
 * con su estado en vez de ocultarse: los movimientos pasados los referencian.
 *
 * El buscador filtra en pantalla lo ya cargado: el catalogo es corto y una
 * consulta por letra no aporta nada.
 */
export default function PaginaProductos() {
  const { usuario, token } = useAuth()
  // El Jefe de área lo consulta: es de todas las sedes (ADR-123).
  const esAdministrador = esAdministracion(usuario)
  const puedeEditar = esAdministradorGeneral(usuario)
  const idCampo = useId()
  const [mostrarInactivos, setMostrarInactivos] = useState(false)
  const [busqueda, setBusqueda] = useState('')

  const { datos, error, cargando } = useConsulta(
    (senal) =>
      listarProductos({ incluirInactivos: mostrarInactivos }, token, senal),
    [token, mostrarInactivos],
    { activa: esAdministrador, traducir: describirError }
  )

  const productos = useMemo(
    () => ordenarPorNombreYActivo(datos ?? [], (uno) => uno.nombre),
    [datos]
  )
  const visibles = useMemo(
    () =>
      productos.filter((uno) =>
        coincide(busqueda, uno.nombre, uno.unidad, etiquetaDeUso(uno.uso))
      ),
    [productos, busqueda]
  )

  if (!esAdministrador) {
    return (
      <div className="pagina productos">
        <header className="pagina__encabezado">
          <h1 className="pagina__titulo">Productos</h1>
        </header>
        <EstadoVacio icono="candado" titulo="Tu usuario no tiene acceso a la gestión de productos." />
      </div>
    )
  }

  return (
    <div className="pagina productos">
      <header className="productos__cabecera">
        <div className="pagina__encabezado">
          <h1 className="pagina__titulo">Productos</h1>
          <p className="pagina__subtitulo">
            {cargando
              ? 'Cargando el catálogo…'
              : `${productos.length} ${productos.length === 1 ? 'producto' : 'productos'}. Las existencias se ven en Inventario.`}
          </p>
        </div>
        <div className="pagina__acciones">
          <label className="casilla">
            <input
              type="checkbox"
              checked={mostrarInactivos}
              onChange={(evento) => setMostrarInactivos(evento.target.checked)}
            />
            Mostrar inactivos
          </label>
          {puedeEditar && (
            <Link className="boton" to="/productos/nuevo">
              <Icono nombre="mas" />
              Nuevo producto
            </Link>
          )}
        </div>
      </header>

      {!error && productos.length > 0 && (
        <div className="listado-herramientas">
          <label className="solo-lectores" htmlFor={`${idCampo}-busqueda`}>
            Buscar productos
          </label>
          <span className="buscador">
            <Icono nombre="buscar" className="buscador__icono" tamano={18} />
            <input
              id={`${idCampo}-busqueda`}
              className="buscador__control"
              type="search"
              placeholder="Buscar por nombre, unidad o uso"
              value={busqueda}
              onChange={(evento) => setBusqueda(evento.target.value)}
            />
          </span>
          {busqueda && (
            <span className="listado-herramientas__recuento">
              {visibles.length} de {productos.length}
            </span>
          )}
        </div>
      )}

      {error && <Alerta titulo="No se pudo cargar" {...error} />}

      {!error && cargando && <EsqueletoListado />}

      {!error && !cargando && productos.length === 0 && (
        <EstadoVacio icono="productos" titulo="Todavía no hay productos. Sin catálogo, los procedimientos no pueden declarar insumos." />
      )}

      {!error && !cargando && productos.length > 0 && visibles.length === 0 && (
        <EstadoVacio busqueda titulo={<>Ningún producto coincide con «{busqueda}».</>} />
      )}

      {!error && !cargando && visibles.length > 0 && (
        <section className="listado">
          <div className="listado__desplazable">
            <table className="tabla">
              <thead>
                <tr>
                  <th scope="col">Producto</th>
                  <th scope="col">Unidad</th>
                  <th scope="col">Uso</th>
                  <th scope="col">Precio de venta</th>
                  <th scope="col">Estado</th>
                  <th scope="col">Inventario</th>
                  <th scope="col">
                    <span className="solo-lectores">Abrir</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibles.map((fila) => (
                  <tr key={fila.id}>
                    <th scope="row">
                      {puedeEditar ? (
                        <Link className="tabla__persona" to={`/productos/${fila.id}`}>
                          <span className="tabla__nombre">{fila.nombre}</span>
                        </Link>
                      ) : (
                        <span className="tabla__persona">
                          <span className="tabla__nombre">{fila.nombre}</span>
                        </span>
                      )}
                    </th>
                    <td>{fila.unidad}</td>
                    <td>{etiquetaDeUso(fila.uso)}</td>
                    <td>{formatearPrecio(fila.precioVenta)}</td>
                    <td>
                      <span
                        className={`etiqueta ${fila.activo ? 'etiqueta--exito' : 'etiqueta--error'}`}
                      >
                        {fila.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                    <td>
                      <Link
                        className="productos__inventario"
                        to={`/inventario?idProducto=${fila.id}`}
                        aria-label={`Ver ${fila.nombre} en inventario`}
                      >
                        Ver en inventario
                      </Link>
                    </td>
                    <td className="tabla__ir">
                      <Icono nombre="despues" tamano={18} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  )
}
