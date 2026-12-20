import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de existencias y movimientos (RF-26; CU-20; ADR-102).
 *
 * Consultar exige alcance sobre la sede; registrar movimientos y traslados
 * es de Recepcion y Administracion. El consumo por atencion no tiene ruta:
 * lo produce la atencion.
 */

export function listarExistencias(idSede, token, senal) {
  return peticion(`/api/inventario/existencias?idSede=${idSede}`, { token, senal })
}

export function listarMovimientos({ idSede, idProducto, tipo, pagina, tamano }, token, senal) {
  const parametros = new URLSearchParams({ idSede: String(idSede) })
  if (idProducto) parametros.set('idProducto', String(idProducto))
  if (tipo) parametros.set('tipo', tipo)
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))
  return peticion(`/api/inventario/movimientos?${parametros}`, { token, senal })
}

/** Entrada, salida o ajuste (la cantidad contada; el sistema registra la diferencia). */
export function registrarMovimiento(datos, token) {
  return peticion('/api/inventario/movimientos', { metodo: 'POST', cuerpo: datos, token })
}

/** Traslado entre sedes: una operacion, dos movimientos (RB-29). */
export function trasladar(datos, token) {
  return peticion('/api/inventario/traslados', { metodo: 'POST', cuerpo: datos, token })
}
