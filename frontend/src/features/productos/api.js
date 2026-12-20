import { peticion } from '../../lib/clienteHttp.js'

/**
 * API del catalogo de productos (RF-26; CU-20; ADR-102).
 *
 * El listado esta abierto a cualquier usuario autenticado: lo usan el
 * procedimiento, la atencion y el inventario. Alta, edicion, minimos y
 * activar/desactivar exigen el rol Administrador en el backend (RB-17).
 */

/** Activos por defecto; `uso` filtra (AMBOS cuenta en los dos); `incluirInactivos` para la gestion. */
export function listarProductos({ uso, incluirInactivos } = {}, token, senal) {
  const parametros = new URLSearchParams()
  if (uso) parametros.set('uso', uso)
  if (incluirInactivos) parametros.set('incluirInactivos', 'true')
  const consulta = parametros.toString()
  return peticion(`/api/productos${consulta ? `?${consulta}` : ''}`, { token, senal })
}

export function obtenerProducto(id, token, senal) {
  return peticion(`/api/productos/${id}`, { token, senal })
}

export function crearProducto(datos, token) {
  return peticion('/api/productos', { metodo: 'POST', cuerpo: datos, token })
}

export function editarProducto(id, datos, token) {
  return peticion(`/api/productos/${id}`, { metodo: 'PUT', cuerpo: datos, token })
}

/** Stock minimo por sede (RB-30): `minimos` es `[{idSede, stockMinimo}]`. */
export function definirMinimos(id, minimos, token) {
  return peticion(`/api/productos/${id}/minimos`, {
    metodo: 'PUT',
    cuerpo: { minimos },
    token,
  })
}

export function activarProducto(id, token) {
  return peticion(`/api/productos/${id}/activar`, { metodo: 'PUT', token })
}

export function desactivarProducto(id, token) {
  return peticion(`/api/productos/${id}/desactivar`, { metodo: 'PUT', token })
}
