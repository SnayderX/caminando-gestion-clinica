import { ErrorApi } from '../../lib/clienteHttp.js'
import { describirErrorApi } from '../../lib/erroresApi.js'

const MENSAJE_DNI_DUPLICADO = 'Ya existe otro paciente con ese DNI.'

/** Codigos propios de pacientes; los comunes (acceso, sede, sin conexion) viven en erroresApi. */
const MENSAJES = {
  dni_duplicado: MENSAJE_DNI_DUPLICADO,
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}

/**
 * Traduce el error de la API a avisos junto al campo culpable, cuando se sabe
 * cual es. Hoy solo el DNI duplicado (ADR-073) senala un campo concreto; el
 * resto se muestra en la alerta del formulario.
 *
 * @returns {Record<string, string>} mensaje por campo; vacio si no aplica
 */
export function erroresDeCampo(error) {
  if (error instanceof ErrorApi && error.codigo === 'dni_duplicado') {
    return { dni: MENSAJE_DNI_DUPLICADO }
  }
  return {}
}
