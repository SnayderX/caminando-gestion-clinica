import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de paquetes de procedimientos en cuotas (reunion del 2026-10-08,
 * ADR-125). El catalogo lo edita el Administrador; asignar, cobrar, anular el
 * cobro y abandonar son de Recepcion y la administracion en la sede del
 * paquete. El backend lo exige de verdad.
 */

export function listarPaquetes(token, senal) {
  return peticion('/api/paquetes', { token, senal })
}

export function crearPaquete(datos, token) {
  return peticion('/api/paquetes', { metodo: 'POST', cuerpo: datos, token })
}

export function editarPaquete(id, datos, token) {
  return peticion(`/api/paquetes/${id}`, { metodo: 'PUT', cuerpo: datos, token })
}

export function listarPaquetesDelPaciente(idPaciente, token, senal) {
  return peticion(`/api/pacientes/${idPaciente}/paquetes`, { token, senal })
}

/** `vencimientos`: una fecha `YYYY-MM-DD` por cuota. */
export function asignarPaquete(idPaciente, datos, token) {
  return peticion(`/api/pacientes/${idPaciente}/paquetes`, { metodo: 'POST', cuerpo: datos, token })
}

export function abandonarPaquete(id, motivo, token) {
  return peticion(`/api/paquetes-paciente/${id}/abandonar`, { metodo: 'PUT', cuerpo: { motivo }, token })
}

export function pagarCuota(id, numero, datos, token) {
  return peticion(`/api/paquetes-paciente/${id}/cuotas/${numero}/pago`, { metodo: 'POST', cuerpo: datos, token })
}

export function anularPagoCuota(id, numero, motivo, token) {
  return peticion(`/api/paquetes-paciente/${id}/cuotas/${numero}/pago/anular`, {
    metodo: 'PUT',
    cuerpo: { motivo },
    token,
  })
}
