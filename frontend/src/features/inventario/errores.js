import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Codigos propios del inventario; los comunes (acceso a sede, sin conexion)
 * viven en erroresApi. Donde el backend ya explica el motivo, se muestra.
 */
const MENSAJES = {
  producto_no_encontrado: 'Ese producto ya no existe.',
  producto_no_aplicable: (error) => ({ mensaje: error.message, detalles: [] }),
  movimiento_invalido: (error) => ({ mensaje: error.message, detalles: [] }),
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
