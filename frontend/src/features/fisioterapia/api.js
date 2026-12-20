import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de Fisioterapia (Fase 2, ADR-097; RF-25, CU-19).
 *
 * Todo cuelga del paciente: la evaluacion vive en su historia clinica y los
 * planes de tratamiento, en `/planes-tratamiento`. Escribir exige el rol
 * Especialista y, en el backend, que el perfil sea de Fisioterapia; la
 * respuesta del listado ya dice si el usuario actual puede (`puedeGestionar`).
 * Las sesiones no se crean aqui: nacen al registrar la atencion de la cita.
 */

/** Abre o reemplaza la ficha de evaluacion fisioterapeutica (una por historia). */
export function guardarEvaluacionFisioterapeutica(idPaciente, datos, token) {
  return peticion(
    `/api/pacientes/${idPaciente}/historia-clinica/evaluacion-fisioterapeutica`,
    { metodo: 'PUT', cuerpo: datos, token }
  )
}

/** Todos los planes del paciente, mas reciente primero, con sus sesiones. */
export function listarPlanes(idPaciente, token, senal) {
  return peticion(`/api/pacientes/${idPaciente}/planes-tratamiento`, {
    token,
    senal,
  })
}

export function abrirPlan(idPaciente, datos, token) {
  return peticion(`/api/pacientes/${idPaciente}/planes-tratamiento`, {
    metodo: 'POST',
    cuerpo: datos,
    token,
  })
}

/** Objetivo, sesiones previstas y fecha de inicio de un plan activo. */
export function editarPlan(idPaciente, idPlan, datos, token) {
  return peticion(`/api/pacientes/${idPaciente}/planes-tratamiento/${idPlan}`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

/** Cierra un plan activo como COMPLETADO o ABANDONADO (este exige motivo). */
export function cerrarPlan(idPaciente, idPlan, datos, token) {
  return peticion(
    `/api/pacientes/${idPaciente}/planes-tratamiento/${idPlan}/cerrar`,
    { metodo: 'PUT', cuerpo: datos, token }
  )
}
