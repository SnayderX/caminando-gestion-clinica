import { describirErrorApi } from '../../lib/erroresApi.js'

/** Códigos propios de parámetros; los comunes viven en `lib/erroresApi.js`. */
const MENSAJES = {
  parametro_invalido:
    'Alguno de los valores está fuera del rango admitido. Revisa los campos.',
}

/** Traduce el error de la API a un mensaje accionable. */
export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
