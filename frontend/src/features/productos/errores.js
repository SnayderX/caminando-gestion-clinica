import { describirErrorApi } from '../../lib/erroresApi.js'

const MENSAJE_DUPLICADO = 'Ya existe un producto con ese nombre.'

const MENSAJES = {
  producto_no_encontrado: 'Este producto ya no existe.',
  producto_duplicado: MENSAJE_DUPLICADO,
  // El backend ya dice que falta (por ejemplo, el precio de un producto que se vende).
  producto_invalido: (error) => ({ mensaje: error.message, detalles: [] }),
  sede_no_encontrada: 'Alguna de las sedes ya no existe.',
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}

/** El nombre duplicado y el precio ausente son los errores que senalan un campo concreto. */
export function erroresDeCampo(error) {
  if (error?.codigo === 'producto_duplicado') {
    return { nombre: MENSAJE_DUPLICADO }
  }
  if (error?.codigo === 'producto_invalido') {
    return { precioVenta: error.message }
  }
  return {}
}
