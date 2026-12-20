import { useEffect, useRef, useState } from 'react'

const DURACION_MS = 650

function prefiereQuieto() {
  return typeof window.matchMedia !== 'function' || window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

/**
 * Cifra que sube hasta su valor en lugar de aparecer de golpe: la primera vez
 * desde cero y despues desde la cifra anterior. Lo que no es un numero (el
 * «…» mientras carga) pasa tal cual, y con «reducir movimiento» tambien.
 */
export function useCifraAnimada(valor) {
  const animar = typeof valor === 'number' && !prefiereQuieto()
  const [mostrada, setMostrada] = useState(0)
  const anterior = useRef(0)

  useEffect(() => {
    if (!animar) return undefined
    const desde = anterior.current
    const inicio = performance.now()
    let marco
    function paso(ahora) {
      const avance = Math.min(1, (ahora - inicio) / DURACION_MS)
      // Sale rapido y frena al llegar: se lee la cifra final, no el recorrido.
      const suavizado = 1 - (1 - avance) ** 3
      const actual = Math.round(desde + (valor - desde) * suavizado)
      setMostrada(actual)
      anterior.current = actual
      if (avance < 1) marco = requestAnimationFrame(paso)
    }
    marco = requestAnimationFrame(paso)
    return () => cancelAnimationFrame(marco)
  }, [valor, animar])

  return animar ? mostrada : valor
}
