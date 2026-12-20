import { ErrorApi } from '../../lib/clienteHttp.js'
import { describirErrorApi } from '../../lib/erroresApi.js'

const MENSAJE_IDENTIFICADOR_DUPLICADO =
  'Ya existe otro usuario con ese identificador de acceso.'

/**
 * Codigos propios de especialistas; los comunes (acceso denegado, sin
 * conexion) viven en `lib/erroresApi.js`. Aqui las sedes van en plural
 * porque el formulario elige varias.
 */
const MENSAJES = {
  especialista_no_encontrado: 'Este especialista ya no existe.',
  identificador_acceso_duplicado: MENSAJE_IDENTIFICADOR_DUPLICADO,
  sede_no_encontrada: 'Alguna de las sedes elegidas ya no existe.',
  especialidad_no_encontrada: 'Alguna de las especialidades elegidas ya no existe.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}

/**
 * Traduce el error de la API a avisos junto al campo culpable, cuando se
 * sabe cual es. Hoy solo el identificador duplicado senala un campo
 * concreto; el resto se muestra en la alerta del formulario.
 *
 * @returns {Record<string, string>} mensaje por campo; vacio si no aplica
 */
export function erroresDeCampo(error) {
  if (error instanceof ErrorApi && error.codigo === 'identificador_acceso_duplicado') {
    return { identificadorAcceso: MENSAJE_IDENTIFICADOR_DUPLICADO }
  }
  return {}
}
