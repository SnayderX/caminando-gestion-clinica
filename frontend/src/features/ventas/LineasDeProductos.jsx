import { useId } from 'react'
import { Link } from 'react-router-dom'
import Icono from '../../shared/Icono.jsx'
import { LINEA_VACIA, cambiarLinea, formatearPrecio, importeDeLinea, quitarLinea } from './ventas.js'
import './ventas.css'

/**
 * Productos y cantidades de una venta, con el importe de cada linea al
 * precio de catalogo. Lo usan Ventas y el cobro de la cita (2026-12-16).
 */
export default function LineasDeProductos({ lineas, productos, alCambiar, deshabilitado, error, leyenda = 'Productos' }) {
  const idCampo = useId()
  return (
    <fieldset className="campo">
      <legend className="campo__etiqueta">{leyenda}</legend>
      {productos.length === 0 ? (
        <p className="campo__ayuda">
          No hay productos de venta con precio. El Administrador los define en{' '}
          <Link to="/productos">Productos</Link>.
        </p>
      ) : (
        <div className="ventas__lineas">
          {lineas.map((linea, indice) => (
            <div className="ventas__linea" key={indice}>
              <div className="campo">
                <label className="campo__etiqueta" htmlFor={`${idCampo}-producto-${indice}`}>
                  Producto
                </label>
                <select
                  id={`${idCampo}-producto-${indice}`}
                  className="campo__control"
                  value={linea.idProducto}
                  disabled={deshabilitado}
                  onChange={(evento) => alCambiar(cambiarLinea(lineas, indice, 'idProducto', evento.target.value))}
                >
                  <option value="">Elige un producto</option>
                  {productos.map((producto) => (
                    <option key={producto.id} value={producto.id}>
                      {producto.nombre} · {formatearPrecio(producto.precioVenta)}
                    </option>
                  ))}
                </select>
              </div>
              <div className="campo">
                <label className="campo__etiqueta" htmlFor={`${idCampo}-cantidad-${indice}`}>
                  Cantidad
                </label>
                <input
                  id={`${idCampo}-cantidad-${indice}`}
                  className="campo__control"
                  type="number"
                  min={1}
                  step={1}
                  value={linea.cantidad}
                  disabled={deshabilitado}
                  onChange={(evento) => alCambiar(cambiarLinea(lineas, indice, 'cantidad', evento.target.value))}
                />
              </div>
              <span className="ventas__linea-importe" aria-label="Importe">
                {formatearPrecio(importeDeLinea(linea, productos))}
              </span>
              <button
                type="button"
                className="ventas__quitar"
                aria-label="Quitar producto"
                disabled={deshabilitado}
                onClick={() => alCambiar(quitarLinea(lineas, indice))}
              >
                <Icono nombre="cerrar" tamano={16} />
              </button>
            </div>
          ))}
          <div>
            <button
              type="button"
              className="boton boton--fantasma"
              disabled={deshabilitado}
              onClick={() => alCambiar([...lineas, LINEA_VACIA])}
            >
              <Icono nombre="mas" />
              Añadir producto
            </button>
          </div>
        </div>
      )}
      {error && <p className="campo__error">{error}</p>}
    </fieldset>
  )
}
