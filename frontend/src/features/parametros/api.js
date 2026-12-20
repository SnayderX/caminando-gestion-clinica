import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de parámetros del sistema (RF-13, ADR-112): el umbral de inasistencias
 * recurrentes. Leer y cambiar es del Administrador; el backend lo exige
 * (`acceso_denegado` si falta).
 */

export function obtenerParametros(token, senal) {
  return peticion('/api/parametros', { token, senal })
}

/** Cambia los dos valores a la vez; devuelve los vigentes con quién y cuándo. */
export function actualizarParametros(datos, token) {
  return peticion('/api/parametros', { metodo: 'PUT', cuerpo: datos, token })
}
