import { describirErrorApi } from '../../lib/erroresApi.js'

const MENSAJE_DUPLICADO = 'Ya existe un procedimiento con ese nombre.'

const MENSAJES = {
  procedimiento_no_encontrado: 'Este procedimiento ya no existe.',
  procedimiento_duplicado: MENSAJE_DUPLICADO,
  especialidad_no_encontrada: 'La especialidad elegida ya no existe.',
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}

/** El nombre duplicado es el unico error que senala un campo concreto. */
export function erroresDeCampo(error) {
  if (error?.codigo === 'procedimiento_duplicado') {
    return { nombre: MENSAJE_DUPLICADO }
  }
  return {}
}
