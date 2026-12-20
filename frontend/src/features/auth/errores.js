import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * Codigos propios de la cuenta (ADR-113); los comunes viven en
 * `lib/erroresApi.js`. El login traduce los suyos en su propia pantalla.
 */
const MENSAJES = {
  contrasena_actual_incorrecta:
    'La contraseña actual no es correcta. Vuelve a escribirla.',
  contrasena_sin_cambio:
    'La contraseña nueva tiene que ser distinta de la actual.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
