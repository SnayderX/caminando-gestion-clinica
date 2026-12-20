import { useEffect, useId, useRef } from 'react'
import { createPortal } from 'react-dom'
import Icono from './Icono.jsx'

/**
 * Dialogo de {@link useConfirmacion}: no se usa directamente. Con `accion:
 * null` es un aviso con un solo boton (`textoVolver`), y `detalles` lista lo
 * que lo explica.
 */
export default function DialogoConfirmacion({
  titulo,
  mensaje,
  detalles = [],
  accion = 'Confirmar',
  textoVolver = 'Volver',
  peligro = false,
  alResponder,
}) {
  const idTitulo = useId()
  const idMensaje = useId()
  const refDialogo = useRef(null)
  const refVolver = useRef(null)

  useEffect(() => {
    const anterior = document.activeElement
    refVolver.current?.focus()
    return () => anterior?.focus?.()
  }, [])

  function alTeclear(evento) {
    if (evento.key === 'Escape') {
      evento.preventDefault()
      alResponder(false)
      return
    }
    if (evento.key !== 'Tab') return
    const botones = refDialogo.current.querySelectorAll('button')
    const primero = botones[0]
    const ultimo = botones[botones.length - 1]
    if (evento.shiftKey && document.activeElement === primero) {
      evento.preventDefault()
      ultimo.focus()
    } else if (!evento.shiftKey && document.activeElement === ultimo) {
      evento.preventDefault()
      primero.focus()
    }
  }

  return createPortal(
    <div className="dialogo-fondo" onMouseDown={() => alResponder(false)}>
      <div
        ref={refDialogo}
        className={`dialogo${peligro ? ' dialogo--peligro' : ''}`}
        role="alertdialog"
        aria-modal="true"
        aria-labelledby={idTitulo}
        aria-describedby={mensaje ? idMensaje : undefined}
        onMouseDown={(evento) => evento.stopPropagation()}
        onKeyDown={alTeclear}
      >
        <span className="dialogo__icono" aria-hidden="true">
          <Icono nombre={peligro ? 'alerta' : 'verificado'} tamano={22} />
        </span>
        <h2 className="dialogo__titulo" id={idTitulo}>
          {titulo}
        </h2>
        {mensaje && (
          <p className="dialogo__mensaje" id={idMensaje}>
            {mensaje}
          </p>
        )}
        {detalles.length > 0 && (
          <ul className="dialogo__detalles">
            {detalles.map((detalle) => (
              <li key={detalle}>{detalle}</li>
            ))}
          </ul>
        )}
        <div className="dialogo__acciones">
          <button
            ref={refVolver}
            type="button"
            className="boton boton--secundario"
            onClick={() => alResponder(false)}
          >
            {textoVolver}
          </button>
          {accion && (
            <button
              type="button"
              className={`boton${peligro ? ' boton--peligro' : ''}`}
              onClick={() => alResponder(true)}
            >
              {accion}
            </button>
          )}
        </div>
      </div>
    </div>,
    document.body
  )
}
