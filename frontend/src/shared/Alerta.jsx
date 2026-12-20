import Icono from './Icono.jsx'

/**
 * Aviso de error asociado a una operacion. Se anuncia en cuanto aparece para
 * que un lector de pantalla lo lea sin mover el foco del formulario.
 */
export default function Alerta({ titulo, mensaje, detalles = [] }) {
  return (
    <div className="alerta" role="alert">
      <Icono nombre="alerta" className="alerta__icono" />
      <div>
        {titulo && <p className="alerta__titulo">{titulo}</p>}
        <p>{mensaje}</p>
        {detalles.length > 0 && (
          <ul className="alerta__detalles">
            {detalles.map((detalle) => (
              <li key={detalle}>{detalle}</li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
