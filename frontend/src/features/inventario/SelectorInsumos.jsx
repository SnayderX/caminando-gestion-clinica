import { useId } from 'react'
import Icono from '../../shared/Icono.jsx'
import { INSUMO_VACIO, cambiarInsumo, quitarInsumo } from './inventario.js'
import './inventario.css'

/**
 * Filas de producto y cantidad (RB-28), compartidas por el procedimiento
 * (lo que declara consumir) y la atencion (lo que consumio de verdad).
 *
 * @param {Array<{id: number, nombre: string, unidad: string}>} productos insumos activos
 * @param {(insumos: Array) => void} alCambiar recibe la lista entera ya cambiada
 */
export default function SelectorInsumos({ insumos, productos, alCambiar, deshabilitado, ayuda }) {
  const idCampo = useId()
  const unidadDe = (idProducto) => productos.find((producto) => String(producto.id) === idProducto)?.unidad ?? ''

  return (
    <div className="insumos">
      {insumos.length === 0 && <p className="campo__ayuda">{ayuda ?? 'Sin insumos.'}</p>}
      {insumos.map((insumo, indice) => (
        <div key={indice} className="insumos__fila">
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-${indice}-producto`}>
              Producto
            </label>
            <select
              id={`${idCampo}-${indice}-producto`}
              className="campo__control"
              value={insumo.idProducto}
              disabled={deshabilitado}
              onChange={(evento) => alCambiar(cambiarInsumo(insumos, indice, 'idProducto', evento.target.value))}
            >
              <option value="">Elige un producto</option>
              {productos.map((producto) => (
                <option key={producto.id} value={producto.id}>
                  {producto.nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="campo">
            <label className="campo__etiqueta" htmlFor={`${idCampo}-${indice}-cantidad`}>
              Cantidad{unidadDe(insumo.idProducto) ? ` (${unidadDe(insumo.idProducto)})` : ''}
            </label>
            <input
              id={`${idCampo}-${indice}-cantidad`}
              className="campo__control"
              type="number"
              min={1}
              step={1}
              value={insumo.cantidad}
              disabled={deshabilitado}
              onChange={(evento) => alCambiar(cambiarInsumo(insumos, indice, 'cantidad', evento.target.value))}
            />
          </div>
          <button
            type="button"
            className="insumos__quitar"
            title="Quitar insumo"
            disabled={deshabilitado}
            onClick={() => alCambiar(quitarInsumo(insumos, indice))}
          >
            <Icono nombre="cerrar" titulo="Quitar insumo" tamano={16} />
          </button>
        </div>
      ))}
      <div>
        <button
          type="button"
          className="boton boton--fantasma"
          disabled={deshabilitado || productos.length === 0}
          onClick={() => alCambiar([...insumos, INSUMO_VACIO])}
        >
          <Icono nombre="mas" tamano={16} />
          Añadir insumo
        </button>
      </div>
    </div>
  )
}
