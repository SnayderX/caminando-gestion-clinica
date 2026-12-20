import { peticion, peticionArchivo } from '../../lib/clienteHttp.js'

/**
 * API de Caja (RF-18, ADR-115). Consultan y cierran Caja y Administracion
 * con alcance sobre la sede; el backend responde `acceso_denegado` o
 * `acceso_sede_denegado` si falta.
 */

export function resumenDelDia({ idSede, fecha }, token, senal) {
  const parametros = new URLSearchParams({ idSede, fecha })
  return peticion(`/api/caja/resumen?${parametros}`, { token, senal })
}

export function cerrarCaja(datos, token) {
  return peticion('/api/caja/cierres', { metodo: 'POST', cuerpo: datos, token })
}

export function listarCierres({ idSede, desde, hasta }, token, senal) {
  const parametros = new URLSearchParams({ idSede, desde, hasta })
  return peticion(`/api/caja/cierres?${parametros}`, { token, senal })
}

/** El cierre como archivo (`pdf` o `csv`), listo para abrir o guardar. */
export function descargarCierre(idCierre, formato, token) {
  return peticionArchivo(`/api/caja/cierres/${idCierre}/${formato}`, { token })
}
