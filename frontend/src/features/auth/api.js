import { peticion } from '../../lib/clienteHttp.js'

/** Login. Devuelve el token emitido y el contexto del usuario. */
export function iniciarSesion({ identificadorAcceso, contrasena }) {
  return peticion('/api/auth/login', {
    metodo: 'POST',
    cuerpo: { identificadorAcceso, contrasena },
  })
}

/** Usuario autenticado, con sus roles, permisos y sedes vigentes. */
export function obtenerUsuarioActual(token, senal) {
  return peticion('/api/auth/yo', { token, senal })
}

/**
 * Cambio de la propia contraseña (ADR-113). El afectado es quien firma la
 * petición: el backend lo saca del token, no del cuerpo. Responde sin cuerpo.
 */
export function cambiarContrasena({ contrasenaActual, contrasenaNueva }, token) {
  return peticion('/api/cuenta/contrasena', {
    metodo: 'PUT',
    cuerpo: { contrasenaActual, contrasenaNueva },
    token,
  })
}
