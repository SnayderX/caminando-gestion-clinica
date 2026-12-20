import { CURVA, alturaDeDolor, puntosCurvaDolor } from './fisioterapia.js'

const GUIAS = [0, 5, 10]

/**
 * Curva de dolor del plan (RF-25): el dolor 0-10 de cada sesion, en el
 * orden de las sesiones. Una sola serie, asi que no lleva leyenda; el titulo
 * de la tarjeta la nombra. Cada punto anuncia su valor al pasar el cursor, y
 * la lista de sesiones de al lado es la vista en tabla de los mismos datos.
 * SVG propio: sin libreria (ADR-063, ADR-092).
 */
export default function CurvaDolor({ sesiones }) {
  const puntos = puntosCurvaDolor(sesiones)
  if (puntos.length === 0) {
    return (
      <p className="fisioterapia__curva-vacia">
        Ninguna sesión registró el dolor todavía.
      </p>
    )
  }

  const trazo = puntos.map((punto) => `${punto.x},${punto.y}`).join(' ')
  const descripcion = puntos.map((punto) => `sesión ${punto.numero}: ${punto.dolor}`).join(', ')

  return (
    <svg
      className="fisioterapia__curva"
      viewBox={`0 0 ${CURVA.ancho} ${CURVA.alto}`}
      role="img"
      aria-label={`Curva de dolor por sesión: ${descripcion}.`}
    >
      {GUIAS.map((dolor) => (
        <g key={dolor}>
          <line
            className="fisioterapia__curva-guia"
            x1={CURVA.margenX}
            x2={CURVA.ancho - CURVA.margenX}
            y1={alturaDeDolor(dolor)}
            y2={alturaDeDolor(dolor)}
          />
          <text
            className="fisioterapia__curva-eje"
            x={CURVA.margenX - 8}
            y={alturaDeDolor(dolor)}
            textAnchor="end"
            dominantBaseline="middle"
          >
            {dolor}
          </text>
        </g>
      ))}
      {puntos.length > 1 && <polyline className="fisioterapia__curva-linea" points={trazo} />}
      {puntos.map((punto) => (
        <g key={punto.numero}>
          <circle className="fisioterapia__curva-punto" cx={punto.x} cy={punto.y} r={4}>
            <title>{`Sesión ${punto.numero}: dolor ${punto.dolor} de 10`}</title>
          </circle>
          <text
            className="fisioterapia__curva-eje"
            x={punto.x}
            y={CURVA.alto - 2}
            textAnchor="middle"
          >
            S{punto.numero}
          </text>
        </g>
      ))}
    </svg>
  )
}
