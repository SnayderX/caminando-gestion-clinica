import { describirErrorApi } from '../../lib/erroresApi.js'

/** Codigos propios de Reportes (ADR-116); los comunes viven en erroresApi. */
const MENSAJES = {
  reporte_no_encontrado: 'Ese reporte no existe.',
  reporte_rango_invalido:
    'El rango de fechas no es válido: revisa que la fecha final no sea anterior a la inicial y que no pase de 366 días.',
}

export function describirError(error) {
  return describirErrorApi(error, MENSAJES)
}
