import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de ventas de productos (RF-27, RF-17 acotado; CU-21, CU-15).
 *
 * Consultar exige alcance sobre la sede (Caja solo consulta); registrar y
 * anular es de Recepcion y Administracion. La venta nace con su pago por el
 * total y se anula anulando ese pago, con motivo.
 */

export function listarVentas({ idSede, idPaciente, pagina, tamano }, token, senal) {
  const parametros = new URLSearchParams({ idSede: String(idSede) })
  if (idPaciente) parametros.set('idPaciente', String(idPaciente))
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))
  return peticion(`/api/ventas?${parametros}`, { token, senal })
}

export function consultarVenta(id, token, senal) {
  return peticion(`/api/ventas/${id}`, { token, senal })
}

export function registrarVenta(datos, token) {
  return peticion('/api/ventas', { metodo: 'POST', cuerpo: datos, token })
}

/** Anula el pago de la venta con motivo; el stock vuelve a la sede. */
export function anularVenta(id, motivo, token) {
  return peticion(`/api/ventas/${id}/anular`, { metodo: 'POST', cuerpo: { motivo }, token })
}
