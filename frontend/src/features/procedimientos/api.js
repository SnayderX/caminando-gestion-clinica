import { peticion } from '../../lib/clienteHttp.js'

/**
 * API del catalogo de procedimientos (RF-23; CU-17; ADR-097).
 *
 * El listado esta abierto a cualquier usuario autenticado: lo usan la
 * atencion y la cita. Alta, edicion y activar/desactivar exigen el rol
 * Administrador en el backend (RB-17).
 */

/** Activos por defecto; `incluirInactivos` para la gestion del Administrador. */
export function listarProcedimientos({ idEspecialidad, incluirInactivos } = {}, token, senal) {
  const parametros = new URLSearchParams()
  if (idEspecialidad) parametros.set('idEspecialidad', String(idEspecialidad))
  if (incluirInactivos) parametros.set('incluirInactivos', 'true')
  const consulta = parametros.toString()
  return peticion(`/api/procedimientos${consulta ? `?${consulta}` : ''}`, { token, senal }).then(
    ordenarPorNombre
  )
}

/**
 * Orden natural por nombre (2026-12-16): «QUIROPODIA #2» antes que «#10», que
 * el orden alfabetico del backend pone detras de «#1». Si la respuesta no es
 * una lista (una pagina, por ejemplo), se devuelve tal cual.
 */
function ordenarPorNombre(procedimientos) {
  if (!Array.isArray(procedimientos)) return procedimientos
  return [...procedimientos].sort((a, b) =>
    (a.nombre ?? '').localeCompare(b.nombre ?? '', 'es', { numeric: true, sensitivity: 'base' })
  )
}

export function obtenerProcedimiento(id, token, senal) {
  return peticion(`/api/procedimientos/${id}`, { token, senal })
}

export function crearProcedimiento(datos, token) {
  return peticion('/api/procedimientos', { metodo: 'POST', cuerpo: datos, token })
}

export function editarProcedimiento(id, datos, token) {
  return peticion(`/api/procedimientos/${id}`, { metodo: 'PUT', cuerpo: datos, token })
}

export function activarProcedimiento(id, token) {
  return peticion(`/api/procedimientos/${id}/activar`, { metodo: 'PUT', token })
}

export function desactivarProcedimiento(id, token) {
  return peticion(`/api/procedimientos/${id}/desactivar`, { metodo: 'PUT', token })
}
