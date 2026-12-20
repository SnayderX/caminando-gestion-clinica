import { describirErrorApi } from '../../lib/erroresApi.js'

/**
 * La auditoria no tiene codigos propios: solo lectura, sin recursos que
 * puedan faltar. Los comunes (acceso denegado, sin conexion, parametro
 * invalido) viven en erroresApi.
 */
export function describirError(error) {
  return describirErrorApi(error, {})
}
