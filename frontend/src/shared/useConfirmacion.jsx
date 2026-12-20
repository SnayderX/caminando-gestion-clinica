import { useCallback, useState } from 'react'
import DialogoConfirmacion from './DialogoConfirmacion.jsx'

/**
 * Pregunta de confirmacion propia, en lugar de window.confirm: se ve como
 * el resto del sistema, dice que pasara y nombra la accion en el boton
 * («Cancelar cita», no «Aceptar»).
 *
 *   const [dialogo, confirmar] = useConfirmacion()
 *   if (!(await confirmar({ titulo, mensaje, accion, peligro }))) return
 *   ...
 *   return <>{...}{dialogo}</>
 *
 * Con `accion: null` es un aviso que hay que leer antes de seguir, en el
 * centro de la pantalla: un solo boton (`textoVolver`) y `detalles` en lista.
 *
 * Escape, el fondo y «Volver» responden que no. El foco empieza en «Volver»
 * (lo seguro), no sale del dialogo y al cerrar vuelve a donde estaba.
 */
export function useConfirmacion() {
  const [pedido, setPedido] = useState(null)

  const confirmar = useCallback(
    (opciones) => new Promise((resolver) => setPedido({ ...opciones, resolver })),
    []
  )

  const responder = useCallback(
    (respuesta) => {
      pedido?.resolver(respuesta)
      setPedido(null)
    },
    [pedido]
  )

  const dialogo = pedido ? <DialogoConfirmacion {...pedido} alResponder={responder} /> : null
  return [dialogo, confirmar]
}

