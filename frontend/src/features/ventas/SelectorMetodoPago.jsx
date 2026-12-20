import { useId } from 'react'
import Icono from '../../shared/Icono.jsx'
import { METODOS_PAGO } from './ventas.js'

/**
 * Metodo de pago en fichas con icono en vez de una lista desplegable: son
 * cinco y se eligen de un vistazo. Por dentro son radios, asi que se
 * recorren con las flechas y el lector los anuncia como grupo.
 */
export default function SelectorMetodoPago({ valor, alCambiar, deshabilitado = false, error = null, ayuda = null }) {
  const id = useId()
  return (
    <fieldset
      className="campo metodos-pago"
      aria-invalid={error ? true : undefined}
      aria-describedby={error ? `${id}-error` : ayuda ? `${id}-ayuda` : undefined}
    >
      <legend className="campo__etiqueta">Método de pago</legend>
      <div className="metodos-pago__fichas">
        {METODOS_PAGO.map((metodo) => (
          <label key={metodo.valor} className="metodos-pago__ficha">
            <input
              type="radio"
              className="metodos-pago__radio"
              name={`${id}-metodo`}
              value={metodo.valor}
              checked={valor === metodo.valor}
              disabled={deshabilitado}
              onChange={() => alCambiar(metodo.valor)}
            />
            <Icono nombre={metodo.icono} tamano={22} className="metodos-pago__icono" />
            <span className="metodos-pago__nombre">{metodo.etiqueta}</span>
          </label>
        ))}
      </div>
      {ayuda && (
        <p className="campo__ayuda" id={`${id}-ayuda`}>
          {ayuda}
        </p>
      )}
      {error && (
        <p className="campo__error" id={`${id}-error`}>
          {error}
        </p>
      )}
    </fieldset>
  )
}
