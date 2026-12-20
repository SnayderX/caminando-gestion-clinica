import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de especialistas (RF-04; CU-04).
 *
 * Todo salvo el listado exige el rol Administrador en el backend (RB-17);
 * aqui no se repite esa comprobacion: si falta, el backend responde
 * `acceso_denegado`. El listado sigue abierto porque la pantalla de citas lo
 * necesita (ADR-087); `features/citas/api.js` tiene su propia funcion para eso.
 */

export function listarEspecialistas(token, senal) {
  return peticion('/api/especialistas', { token, senal })
}

export function obtenerEspecialista(id, token, senal) {
  return peticion(`/api/especialistas/${id}`, { token, senal })
}

/** Alta: crea la cuenta con el rol Especialista y el perfil a la vez (ADR-090). */
export function crearEspecialista(datos, token) {
  return peticion('/api/especialistas', { metodo: 'POST', cuerpo: datos, token })
}

/** Edicion de nombre, sedes y especialidades. Las credenciales no viajan aqui. */
export function editarEspecialista(id, datos, token) {
  return peticion(`/api/especialistas/${id}`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

export function activarEspecialista(id, token) {
  return peticion(`/api/especialistas/${id}/activar`, { metodo: 'PUT', token })
}

export function desactivarEspecialista(id, token) {
  return peticion(`/api/especialistas/${id}/desactivar`, {
    metodo: 'PUT',
    token,
  })
}

/** Catalogo de especialidades (ADR-060). */
export function listarEspecialidades(token, senal) {
  return peticion('/api/especialidades', { token, senal })
}
