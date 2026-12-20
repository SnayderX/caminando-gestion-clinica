import { useEffect, useRef, useState } from 'react'

/** Donde se escribe, una tecla es texto y no un atajo. */
function escribiendo(objetivo) {
  if (!(objetivo instanceof HTMLElement)) return false
  return objetivo.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(objetivo.tagName)
}

/**
 * Atajos de teclado de la agenda: ← y → cambian de dia, H vuelve a hoy, N
 * abre una cita nueva (si quien mira puede agendar) y ? muestra la ayuda.
 *
 * Callan mientras se escribe en un campo, con Ctrl, Cmd o Alt pulsados (son
 * atajos del navegador) y con un dialogo abierto: el panel de una cita o una
 * confirmacion tienen sus propias teclas.
 */
export function useAtajosAgenda({ anterior, siguiente, hoy, nueva = null }) {
  const [ayudaAbierta, setAyudaAbierta] = useState(false)
  const acciones = useRef({ anterior, siguiente, hoy, nueva })
  useEffect(() => {
    acciones.current = { anterior, siguiente, hoy, nueva }
  })

  useEffect(() => {
    function alTeclear(evento) {
      if (evento.defaultPrevented || evento.ctrlKey || evento.metaKey || evento.altKey) return
      if (escribiendo(evento.target)) return
      if (document.querySelector('[aria-modal="true"]')) return
      const { anterior, siguiente, hoy, nueva } = acciones.current
      const accion = {
        ArrowLeft: anterior,
        ArrowRight: siguiente,
        h: hoy,
        H: hoy,
        n: nueva,
        N: nueva,
        '?': () => setAyudaAbierta(true),
      }[evento.key]
      if (!accion) return
      evento.preventDefault()
      accion()
    }
    window.addEventListener('keydown', alTeclear)
    return () => window.removeEventListener('keydown', alTeclear)
  }, [])

  return {
    ayudaAbierta,
    abrirAyuda: () => setAyudaAbierta(true),
    cerrarAyuda: () => setAyudaAbierta(false),
  }
}
