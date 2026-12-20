import Icono from '../../shared/Icono.jsx'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
import { etiquetaDeMetodoPago, iconoDeMetodoPago } from './ventas.js'

/**
 * Con que se pago: el metodo con su icono o, si el pago se dividio (decision
 * del 2026-12-10), cada metodo con lo que se cobro con el.
 */
export default function MetodoDelPago({ pago }) {
  const partes = pago.partes ?? []
  if (partes.length <= 1) {
    const metodo = pago.metodo ?? partes[0]?.metodo
    return (
      <span className="metodo-pago">
        <Icono nombre={iconoDeMetodoPago(metodo)} tamano={16} />
        {etiquetaDeMetodoPago(metodo)}
      </span>
    )
  }
  return (
    <span className="metodo-pago__partes">
      {partes.map((parte) => (
        <span key={parte.metodo} className="metodo-pago">
          <Icono nombre={iconoDeMetodoPago(parte.metodo)} tamano={16} />
          {etiquetaDeMetodoPago(parte.metodo)} · {formatearPrecio(parte.monto)}
        </span>
      ))}
    </span>
  )
}
