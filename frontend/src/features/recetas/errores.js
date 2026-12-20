import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Codigos que la pantalla de recetas puede recibir; los comunes (acceso,
 * paciente, sin conexion) viven en erroresApi.
 */
const MENSAJES = {
  cita_no_encontrada: 'Esta cita ya no existe.',
  atencion_no_encontrada:
    'Esta cita todavía no tiene una atención registrada; la receta se emite desde ella.',
  documento_no_encontrado: 'El PDF de esta receta ya no está disponible.',
  contenido_documento_no_disponible:
    'El PDF de esta receta no está disponible. Avisa al equipo técnico.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
