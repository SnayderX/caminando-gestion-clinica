/** Espera a pantalla completa mientras se restaura la sesion. */
export default function PantallaCarga({ mensaje = 'Cargando…' }) {
  return (
    <div className="cargando" role="status">
      <span className="cargando__pulso" aria-hidden="true" />
      <span>{mensaje}</span>
    </div>
  )
}
