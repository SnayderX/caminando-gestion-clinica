import { describirErrorApi } from '../../lib/erroresApi.js'

/** Codigos propios de Caja (ADR-115); los comunes viven en erroresApi. */
const MENSAJES = {
  cierre_ya_existe: 'La caja de ese día ya estaba cerrada.',
  cierre_fecha_invalida: 'No se puede cerrar un día que todavía no termina.',
  cierre_no_encontrado: 'Ese cierre ya no existe.',
  dia_cerrado: (error) => ({ mensaje: error.message, detalles: [] }),
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
