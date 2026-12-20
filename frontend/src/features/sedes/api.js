import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de sedes (RF-02, CU-03; ADR-111).
 *
 * El listado lo lee cualquier usuario (alimenta los selectores de sede y vive
 * en `pacientes/api.js` como `listarSedes`); alta, detalle, edicion y
 * activar/desactivar exigen el rol Administrador en el backend (RB-17). Si
 * falta, el backend responde `acceso_denegado`.
 */

export function obtenerSede(id, token, senal) {
  return peticion(`/api/sedes/${id}`, { token, senal })
}

/** Alta. El codigo se fija aqui y no cambia despues: forma el codigo de paciente (RB-14). */
export function crearSede(datos, token) {
  return peticion('/api/sedes', { metodo: 'POST', cuerpo: datos, token })
}

/** Edicion de nombre y contacto. El codigo y el estado no viajan aqui. */
export function editarSede(id, datos, token) {
  return peticion(`/api/sedes/${id}`, { metodo: 'PUT', cuerpo: datos, token })
}

export function activarSede(id, token) {
  return peticion(`/api/sedes/${id}/activar`, { metodo: 'PUT', token })
}

/** No hay eliminacion: una sede desactivada conserva lo suyo y no recibe registros nuevos. */
export function desactivarSede(id, token) {
  return peticion(`/api/sedes/${id}/desactivar`, { metodo: 'PUT', token })
}
