import { ErrorApi } from '../../lib/clienteHttp.js'
import { describirErrorApi } from '../../lib/erroresApi.js'

const MENSAJE_CODIGO_DUPLICADO = 'Ya existe otra sede con ese código.'

/**
 * Codigos propios de sedes; los comunes (acceso denegado, sin conexion)
 * viven en `lib/erroresApi.js`.
 */
const MENSAJES = {
  sede_no_encontrada: 'Esta sede ya no existe.',
  sede_codigo_duplicado: MENSAJE_CODIGO_DUPLICADO,
  sede_inactiva:
    'La sede está desactivada y no recibe citas ni pacientes nuevos.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}

/**
 * Traduce el error de la API a avisos junto al campo culpable, cuando se
 * sabe cual es. Solo el codigo duplicado senala un campo concreto.
 *
 * @returns {Record<string, string>} mensaje por campo; vacio si no aplica
 */
export function erroresDeCampo(error) {
  if (error instanceof ErrorApi && error.codigo === 'sede_codigo_duplicado') {
    return { codigo: MENSAJE_CODIGO_DUPLICADO }
  }
  return {}
}
