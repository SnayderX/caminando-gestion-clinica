import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de usuarios y roles (RF-01, RF-03; CU-02).
 *
 * Toda la gestion de cuentas exige el rol Administrador en el backend
 * (RB-17); aqui no se repite esa comprobacion: si falta, el backend responde
 * `acceso_denegado`.
 */

export function listarUsuarios(token, senal) {
  return peticion('/api/usuarios', { token, senal })
}

export function obtenerUsuario(id, token, senal) {
  return peticion(`/api/usuarios/${id}`, { token, senal })
}

/** Alta. La contraseña la fija el Administrador (ADR-058). */
export function crearUsuario(datos, token) {
  return peticion('/api/usuarios', { metodo: 'POST', cuerpo: datos, token })
}

/** Edicion de nombre, roles y sedes. El identificador de acceso y la contraseña no viajan aqui. */
export function editarUsuario(id, datos, token) {
  return peticion(`/api/usuarios/${id}`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

export function activarUsuario(id, token) {
  return peticion(`/api/usuarios/${id}/activar`, { metodo: 'PUT', token })
}

/** Devuelve los intentos de inicio de sesion a una cuenta bloqueada (decision del 2026-12-12). */
export function desbloquearUsuario(id, token) {
  return peticion(`/api/usuarios/${id}/desbloquear`, { metodo: 'PUT', token })
}

export function desactivarUsuario(id, token) {
  return peticion(`/api/usuarios/${id}/desactivar`, { metodo: 'PUT', token })
}

/** Restablecimiento de la contraseña por el Administrador (ADR-113). Responde sin cuerpo. */
export function restablecerContrasena(id, contrasenaNueva, token) {
  return peticion(`/api/usuarios/${id}/contrasena`, {
    metodo: 'PUT',
    cuerpo: { contrasenaNueva },
    token,
  })
}

/** Roles disponibles para asignar (ADR-049). */
export function listarRoles(token, senal) {
  return peticion('/api/roles', { token, senal })
}
