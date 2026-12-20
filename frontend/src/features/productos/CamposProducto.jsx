import { useId } from 'react'
import { USOS, seVende } from './datosProducto.js'

/**
 * Nombre, unidad, uso y precio de venta, compartidos por el alta y la
 * edicion (CU-20). El precio solo se pide si el producto se vende: los
 * insumos de un tratamiento no se cobran (ADR-104).
 *
 * @param {{clave: string}} errores mensaje por campo invalido, indexado por clave
 */
export default function CamposProducto({ datos, alCambiar, deshabilitado, errores = {} }) {
  const idCampo = useId()

  return (
    <div className="productos__campos">
      <div className="campo productos__campo--ancho">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-nombre`}>
          Nombre
        </label>
        <input
          id={`${idCampo}-nombre`}
          className="campo__control"
          type="text"
          maxLength={120}
          value={datos.nombre}
          disabled={deshabilitado}
          aria-invalid={errores.nombre ? true : undefined}
          onChange={(evento) => alCambiar('nombre', evento.target.value)}
        />
        {errores.nombre && <p className="campo__error">{errores.nombre}</p>}
      </div>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-unidad`}>
          Unidad
        </label>
        <input
          id={`${idCampo}-unidad`}
          className="campo__control"
          type="text"
          maxLength={30}
          placeholder="unidad, par, caja, frasco…"
          value={datos.unidad}
          disabled={deshabilitado}
          aria-invalid={errores.unidad ? true : undefined}
          onChange={(evento) => alCambiar('unidad', evento.target.value)}
        />
        {errores.unidad ? (
          <p className="campo__error">{errores.unidad}</p>
        ) : (
          <p className="campo__ayuda">En qué se cuenta. Las cantidades son enteras.</p>
        )}
      </div>

      <div className="campo">
        <label className="campo__etiqueta" htmlFor={`${idCampo}-uso`}>
          Uso
        </label>
        <select
          id={`${idCampo}-uso`}
          className="campo__control"
          value={datos.uso}
          disabled={deshabilitado}
          onChange={(evento) => alCambiar('uso', evento.target.value)}
        >
          {USOS.map((uso) => (
            <option key={uso.valor} value={uso.valor}>
              {uso.etiqueta}
            </option>
          ))}
        </select>
        <p className="campo__ayuda">Un insumo lo consume la atención; una venta la compra el paciente.</p>
      </div>

      {seVende(datos.uso) && (
        <div className="campo">
          <label className="campo__etiqueta" htmlFor={`${idCampo}-precio`}>
            Precio de venta (S/)
          </label>
          <input
            id={`${idCampo}-precio`}
            className="campo__control"
            type="number"
            min={0}
            step="0.01"
            value={datos.precioVenta}
            disabled={deshabilitado}
            aria-invalid={errores.precioVenta ? true : undefined}
            onChange={(evento) => alCambiar('precioVenta', evento.target.value)}
          />
          {errores.precioVenta ? (
            <p className="campo__error">{errores.precioVenta}</p>
          ) : (
            <p className="campo__ayuda">Único para todas las sedes. Los insumos de un tratamiento no se cobran.</p>
          )}
        </div>
      )}
    </div>
  )
}
