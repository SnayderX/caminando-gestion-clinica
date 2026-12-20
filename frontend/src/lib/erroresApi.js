import { CODIGO_SIN_CONEXION, ErrorApi } from './clienteHttp.js'

/**
 * Mensajes de los codigos que emite mas de un modulo del backend. Cada
 * feature anade los suyos en su `errores.js` pasandolos a
 * {@link describirErrorApi}; asi un mensaje comun se cambia en un solo sitio.
 */
export const MENSAJES_COMUNES = {
  acceso_denegado: 'Tu usuario no tiene permisos para esta operación.',
  acceso_sede_denegado: 'No tienes acceso a esa sede. Elige una de las tuyas.',
  sede_no_encontrada: 'La sede elegida ya no existe.',
  paciente_no_encontrado: 'Este paciente ya no existe.',
  [CODIGO_SIN_CONEXION]:
    'No se pudo contactar con el servidor. Vuelve a intentarlo en unos segundos.',
}

const GENERICO = { mensaje: 'La operación no se pudo completar.', detalles: [] }

/**
 * Traduce el error de la API a un mensaje accionable `{mensaje, detalles}`,
 * listo para `<Alerta {...error} />`.
 *
 * @param {unknown} error lo que rechazo la peticion
 * @param {Record<string, string | ((error: ErrorApi) => {mensaje: string, detalles: string[]})>} propios
 *     mensajes de la feature, por codigo; tienen prioridad sobre los comunes.
 *     Un valor funcion recibe el error, para los casos en que el mensaje que
 *     envia el backend es el que hay que mostrar.
 */
export function describirErrorApi(error, propios = {}) {
  if (!(error instanceof ErrorApi)) return GENERICO

  const propio = propios[error.codigo]
  if (typeof propio === 'function') return propio(error)
  if (typeof propio === 'string') return { mensaje: propio, detalles: [] }

  const comun = MENSAJES_COMUNES[error.codigo]
  if (comun) return { mensaje: comun, detalles: [] }

  return { mensaje: error.message, detalles: error.detalles }
}
