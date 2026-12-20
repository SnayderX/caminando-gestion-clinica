import { peticion } from '../../lib/clienteHttp.js'

/**
 * API del registro de auditoria (RF-22, CU-20; ADR-109). Solo lectura y solo
 * para el Administrador; el backend lo exige. Todos los filtros son
 * opcionales: sin ninguno, el registro entero de la accion mas reciente a la
 * mas antigua.
 */
export function listarAuditoria(
  {
    desde,
    hasta,
    identificadorAcceso,
    accion,
    tipoRecurso,
    idRecurso,
    pagina,
    tamano,
  },
  token,
  senal
) {
  const parametros = new URLSearchParams()
  if (desde) parametros.set('desde', desde)
  if (hasta) parametros.set('hasta', hasta)
  if (identificadorAcceso)
    parametros.set('identificadorAcceso', identificadorAcceso)
  if (accion) parametros.set('accion', accion)
  if (tipoRecurso) parametros.set('tipoRecurso', tipoRecurso)
  if (idRecurso) parametros.set('idRecurso', String(idRecurso))
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))
  const consulta = parametros.toString()
  return peticion(`/api/auditoria${consulta ? `?${consulta}` : ''}`, {
    token,
    senal,
  })
}

/** Acciones y tipos de recurso que existen hoy en el registro, para los filtros. */
export function obtenerCatalogoAuditoria(token, senal) {
  return peticion('/api/auditoria/catalogo', { token, senal })
}
