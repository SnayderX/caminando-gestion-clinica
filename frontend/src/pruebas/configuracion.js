import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

// Node 25+ trae un `localStorage` global propio que, sin `--localstorage-file`,
// queda indefinido y tapa el de jsdom. Las pantallas lo tratan como opcional,
// pero las pruebas que lo limpian entre casos necesitan uno de verdad. Se
// instala uno en memoria solo cuando falta, para que `npm test` de el mismo
// resultado en Node 22 (el del CI) que en Node 26.
function almacenEnMemoria() {
  const datos = new Map()
  return {
    get length() {
      return datos.size
    },
    key: (indice) => [...datos.keys()][indice] ?? null,
    getItem: (clave) => (datos.has(clave) ? datos.get(clave) : null),
    setItem: (clave, valor) => datos.set(String(clave), String(valor)),
    removeItem: (clave) => datos.delete(clave),
    clear: () => datos.clear(),
  }
}

function asegurarAlmacenamiento(nombre) {
  let existe = false
  try {
    existe = Boolean(window[nombre])
  } catch {
    existe = false
  }
  if (!existe) {
    Object.defineProperty(window, nombre, {
      value: almacenEnMemoria(),
      configurable: true,
    })
  }
}

asegurarAlmacenamiento('localStorage')
asegurarAlmacenamiento('sessionStorage')

// Sin `globals` en la configuracion, Testing Library no encuentra `afterEach`
// para desmontar sola; se hace aqui, y de paso se limpian los mocks.
afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
})
