import Icono from '../../shared/Icono.jsx'

/**
 * Ilustracion del acceso: un camino de pisadas que avanza, como la marca
 * (dos apoyos sucesivos), y tres tarjetas con lo que la clinica encuentra
 * dentro. Es decoracion: no lleva datos reales ni se lee en voz alta.
 *
 * Las pisadas se calculan sobre una curva para que el camino gire con
 * naturalidad; los colores y las animaciones viven en login.css, y con
 * «reducir movimiento» todo queda quieto.
 */

// Curva cuadratica del camino, de abajo a la izquierda hacia arriba a la derecha.
const INICIO = { x: 60, y: 520 }
const CONTROL = { x: 520, y: 440 }
const FIN = { x: 340, y: 40 }
const PASOS = 9
const SEPARACION = 22

function puntoEn(t) {
  const u = 1 - t
  return {
    x: u * u * INICIO.x + 2 * u * t * CONTROL.x + t * t * FIN.x,
    y: u * u * INICIO.y + 2 * u * t * CONTROL.y + t * t * FIN.y,
  }
}

function direccionEn(t) {
  return {
    x: 2 * (1 - t) * (CONTROL.x - INICIO.x) + 2 * t * (FIN.x - CONTROL.x),
    y: 2 * (1 - t) * (CONTROL.y - INICIO.y) + 2 * t * (FIN.y - CONTROL.y),
  }
}

/** Cada pisada: centro desplazado a su lado del camino y girada hacia donde avanza. */
const PISADAS = Array.from({ length: PASOS }, (_, i) => {
  const t = 0.06 + (i / (PASOS - 1)) * 0.88
  const punto = puntoEn(t)
  const direccion = direccionEn(t)
  const largo = Math.hypot(direccion.x, direccion.y)
  const lado = i % 2 === 0 ? -1 : 1
  // Perpendicular a la direccion, hacia la izquierda o la derecha del camino.
  const x = punto.x + (-direccion.y / largo) * SEPARACION * lado
  const y = punto.y + (direccion.x / largo) * SEPARACION * lado
  const angulo = (Math.atan2(direccion.y, direccion.x) * 180) / Math.PI + 90
  return { x, y, angulo, izquierda: lado < 0 }
})

const CAMINO = `M${INICIO.x} ${INICIO.y} Q${CONTROL.x} ${CONTROL.y} ${FIN.x} ${FIN.y}`

/** Una planta del pie derecho, de unos 36 x 70, con el talon en el origen inferior. */
function Pie({ izquierda }) {
  return (
    <g transform={izquierda ? 'scale(-1 1)' : undefined}>
      <path d="M2 -40c7 0 11 6 11 15 0 8-4 12-5 18-1 5 0 10-5 10s-9-4-9-10c0-5 2-9 1-15-1-10 1-18 7-18Z" />
      <ellipse cx="-1" cy="4" rx="6.5" ry="8" />
      <circle cx="7.5" cy="-47" r="4.2" />
      <circle cx="0.5" cy="-49.5" r="3.2" />
      <circle cx="-5" cy="-47.5" r="2.8" />
      <circle cx="-9.5" cy="-43.5" r="2.4" />
      <circle cx="-12.5" cy="-38.5" r="2" />
    </g>
  )
}

const TARJETAS = [
  { icono: 'citas', titulo: 'Agenda de las tres sedes', detalle: 'Columnas por especialista' },
  { icono: 'historia', titulo: 'Historia clínica', detalle: 'Antecedentes y atenciones' },
  { icono: 'caja', titulo: 'Caja y ventas', detalle: 'Cobros y cierre del día' },
]

export default function IlustracionAcceso() {
  return (
    <div className="acceso-ilustracion" aria-hidden="true">
      <svg className="acceso-ilustracion__lienzo" viewBox="0 0 640 560" preserveAspectRatio="xMidYMid meet">
        <circle className="acceso-ilustracion__halo" cx="330" cy="290" r="240" />
        <circle className="acceso-ilustracion__halo" cx="330" cy="290" r="165" />
        <path className="acceso-ilustracion__camino" d={CAMINO} />
        <g className="acceso-ilustracion__pisadas">
          {PISADAS.map((pisada, indice) => (
            <g
              key={indice}
              className="acceso-ilustracion__pisada"
              transform={`translate(${pisada.x.toFixed(1)} ${pisada.y.toFixed(1)}) rotate(${pisada.angulo.toFixed(1)}) scale(0.8)`}
            >
              <Pie izquierda={pisada.izquierda} />
            </g>
          ))}
        </g>
      </svg>

      <ul className="acceso-ilustracion__tarjetas">
        {TARJETAS.map((tarjeta) => (
          <li key={tarjeta.titulo} className="acceso-ilustracion__tarjeta">
            <span className="acceso-ilustracion__icono">
              <Icono nombre={tarjeta.icono} tamano={18} />
            </span>
            <span>
              <span className="acceso-ilustracion__titulo">{tarjeta.titulo}</span>
              <span className="acceso-ilustracion__detalle">{tarjeta.detalle}</span>
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}
