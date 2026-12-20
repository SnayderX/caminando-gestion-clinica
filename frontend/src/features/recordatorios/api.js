import { peticion } from '../../lib/clienteHttp.js'

/**
 * Recordatorios con fecha del paciente (reunion del 2026-10-08, ADR-125). Los
 * ve quien ve cobranza; los crean y marcan hechos Recepcion y la
 * administracion. El backend lo exige.
 */

export function listarRecordatorios(idPaciente, token, senal) {
  return peticion(`/api/pacientes/${idPaciente}/recordatorios`, { token, senal })
}

export function crearRecordatorio(idPaciente, datos, token) {
  return peticion(`/api/pacientes/${idPaciente}/recordatorios`, { metodo: 'POST', cuerpo: datos, token })
}

export function marcarRecordatorioHecho(id, token) {
  return peticion(`/api/recordatorios/${id}/hecho`, { metodo: 'PUT', token })
}
