import { useEffect, useId, useRef } from 'react'
import { createPortal } from 'react-dom'
import Icono from './Icono.jsx'

const ENFOCABLES =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'

/**
 * Panel que entra desde la derecha sobre la pantalla actual, para ver o
 * atender algo sin perder lo que hay detras (la agenda, por ejemplo).
 *
 * Es un dialogo modal: el foco entra en el panel, Tab no sale de el, Escape
 * o un clic en el velo lo cierran y, al cerrarse, el foco vuelve a donde
 * estaba. `acciones` va en la barra superior, junto al boton de cerrar.
 */
export default function PanelLateral({ titulo, acciones = null, alCerrar, children }) {
  const idTitulo = useId()
  const refPanel = useRef(null)
  const refCerrar = useRef(null)
  const refAlCerrar = useRef(alCerrar)
  useEffect(() => {
    refAlCerrar.current = alCerrar
  })

  useEffect(() => {
    const anterior = document.activeElement
    refCerrar.current?.focus()
    return () => anterior?.focus?.()
  }, [])

  function alTeclear(evento) {
    // Un dialogo abierto dentro del panel (una confirmacion) ya atendio la tecla.
    if (evento.defaultPrevented) return
    if (evento.key === 'Escape') {
      evento.preventDefault()
      refAlCerrar.current()
      return
    }
    if (evento.key !== 'Tab') return
    const enfocables = [...refPanel.current.querySelectorAll(ENFOCABLES)]
    if (enfocables.length === 0) return
    const primero = enfocables[0]
    const ultimo = enfocables[enfocables.length - 1]
    if (evento.shiftKey && document.activeElement === primero) {
      evento.preventDefault()
      ultimo.focus()
    } else if (!evento.shiftKey && document.activeElement === ultimo) {
      evento.preventDefault()
      primero.focus()
    }
  }

  return createPortal(
    <div className="panel-lateral-fondo" onMouseDown={() => refAlCerrar.current()}>
      <div
        ref={refPanel}
        className="panel-lateral"
        role="dialog"
        aria-modal="true"
        aria-labelledby={idTitulo}
        onMouseDown={(evento) => evento.stopPropagation()}
        onKeyDown={alTeclear}
      >
        <div className="panel-lateral__barra">
          <h2 className="panel-lateral__titulo" id={idTitulo}>
            {titulo}
          </h2>
          {acciones}
          <button
            ref={refCerrar}
            type="button"
            className="panel-lateral__cerrar"
            aria-label="Cerrar panel"
            onClick={() => refAlCerrar.current()}
          >
            <Icono nombre="cerrar" tamano={20} />
          </button>
        </div>
        <div className="panel-lateral__contenido">{children}</div>
      </div>
    </div>,
    document.body
  )
}
