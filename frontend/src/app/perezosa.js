import { lazy } from 'react'

/**
 * lazy() de React con precarga. Con un lazy() normal, la primera vez que se
 * dibuja la pantalla React la da por pendiente aunque el archivo ya este en
 * memoria: muestra la silueta y retiene la pantalla real ~300 ms (agrupa las
 * revelaciones de Suspense). Medido en un celular con 4G lenta, del login al
 * Inicio pasaba de 0,3 s a 0,5 s aun con la pantalla precargada.
 *
 * Si el modulo ya llego, se entrega con una promesa que responde en el acto:
 * React la lee resuelta en el mismo dibujo y no suspende.
 */
export default function perezosa(cargar) {
  let modulo = null
  const precargar = () =>
    cargar().then((cargado) => {
      modulo = cargado
      return cargado
    })
  const Pantalla = lazy(() =>
    modulo ? { then: (resolver) => resolver(modulo) } : precargar()
  )
  Pantalla.precargar = precargar
  return Pantalla
}
