import { useCallback, useState } from 'react'

/**
 * Tema claro u oscuro. Arranca siempre en claro (decision del 2026-12-09:
 * no sigue al tema del sistema operativo); el oscuro es opcional y, una vez
 * elegido, queda guardado en este equipo. Se aplica como `data-tema` en
 * <html>: los colores salen de los tokens de index.css, que el tema oscuro
 * redefine. public/tema.js hace la primera aplicacion antes de pintar.
 */
const CLAVE = 'caminando.tema'

export function temaVigente() {
  try {
    return window.localStorage.getItem(CLAVE) === 'oscuro' ? 'oscuro' : 'claro'
  } catch {
    return 'claro'
  }
}

function aplicar(tema) {
  document.documentElement.dataset.tema = tema
}

export function useTema() {
  const [tema, setTema] = useState(temaVigente)

  const alternar = useCallback(() => {
    const nuevo = document.documentElement.dataset.tema === 'oscuro' ? 'claro' : 'oscuro'
    try {
      window.localStorage.setItem(CLAVE, nuevo)
    } catch {
      // Sin almacenamiento (modo privado estricto) vale solo para esta visita.
    }
    // Un instante sin transiciones: si no, cada superficie se fundiria a su
    // ritmo y el cambio se veria a trompicones.
    const raiz = document.documentElement
    raiz.classList.add('tema-cambiando')
    aplicar(nuevo)
    setTema(nuevo)
    window.setTimeout(() => raiz.classList.remove('tema-cambiando'), 50)
  }, [])

  return { tema, alternar }
}
