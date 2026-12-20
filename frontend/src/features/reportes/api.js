import { peticion, peticionArchivo } from '../../lib/clienteHttp.js'

/**
 * API de Reportes (RF-19, RF-20; ADR-116). Los ven Caja y Administracion; el
 * backend responde `acceso_denegado` o `acceso_sede_denegado` si falta.
 */

function parametrosDe({ idSede, desde, hasta, idEspecialista }) {
  const parametros = new URLSearchParams({ desde, hasta })
  if (idSede) parametros.set('idSede', idSede)
  if (idEspecialista) parametros.set('idEspecialista', idEspecialista)
  return parametros
}

export function obtenerReporte({ nombre, idSede, desde, hasta, idEspecialista }, token, senal) {
  return peticion(`/api/reportes/${nombre}?${parametrosDe({ idSede, desde, hasta, idEspecialista })}`, {
    token,
    senal,
  })
}

/** El reporte como archivo (`pdf` o `csv`), listo para abrir o guardar. */
export function descargarReporte(nombre, formato, { idSede, desde, hasta, idEspecialista }, token) {
  return peticionArchivo(
    `/api/reportes/${nombre}/${formato}?${parametrosDe({ idSede, desde, hasta, idEspecialista })}`,
    { token }
  )
}
