import Icono from './Icono.jsx'

/**
 * Estado vacio de una pantalla o seccion: icono del modulo, que pasa y, si
 * hace falta, que hacer. El texto distingue «no hay nada todavia» de «la
 * busqueda no encontro nada» (Sistema Visual, patron de una pantalla); por
 * eso lo pone quien lo usa. Con {@code busqueda} el icono es la lupa.
 */
export default function EstadoVacio({ icono, titulo, detalle, busqueda = false, children, className = '' }) {
  return (
    <div className={`vacio ${className}`.trim()}>
      <span className="vacio__icono" aria-hidden="true">
        <Icono nombre={busqueda ? 'buscar' : icono} tamano={26} />
      </span>
      <p className="vacio__titulo">{titulo}</p>
      {detalle && <p className="vacio__detalle">{detalle}</p>}
      {children}
    </div>
  )
}
