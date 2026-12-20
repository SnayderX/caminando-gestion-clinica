import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Codigos propios de las ventas; los comunes (acceso a sede, paciente, sin
 * conexion) viven en erroresApi. Donde el backend ya explica el motivo, se
 * muestra.
 */
const MENSAJES = {
  venta_no_encontrada: 'Esa venta ya no existe.',
  venta_invalida: (error) => ({ mensaje: error.message, detalles: [] }),
  pago_ya_anulado: 'Esta venta ya estaba anulada.',
  producto_no_encontrado: 'Uno de los productos ya no existe.',
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
