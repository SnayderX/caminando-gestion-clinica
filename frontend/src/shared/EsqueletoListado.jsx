/**
 * Silueta de un listado mientras carga: la forma de lo que va a llegar en
 * lugar de una pantalla en blanco. Es decoracion; quien lo usa anuncia la
 * carga con su texto (el subtitulo de la pagina). Con «reducir movimiento»
 * el brillo se queda quieto (index.css).
 */
const ANCHOS = ['62%', '48%', '70%', '55%', '66%', '44%', '58%', '51%']

export default function EsqueletoListado({ filas = 6 }) {
  return (
    <div className="listado esqueleto" aria-hidden="true">
      {Array.from({ length: filas }, (_, indice) => (
        <div key={indice} className="esqueleto__fila">
          <span className="esqueleto__bloque esqueleto__bloque--avatar" />
          <span className="esqueleto__textos">
            <span className={`esqueleto__bloque esqueleto__bloque--linea esqueleto__ancho-${indice % ANCHOS.length}`} />
            <span className="esqueleto__bloque esqueleto__bloque--detalle" />
          </span>
          <span className="esqueleto__bloque esqueleto__bloque--dato" />
          <span className="esqueleto__bloque esqueleto__bloque--dato" />
        </div>
      ))}
    </div>
  )
}
