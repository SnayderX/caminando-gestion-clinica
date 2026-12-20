import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de la historia clinica (RF-11).
 *
 * Cuelga del paciente porque la relacion es 1:1 (ADR-038). La historia se abre
 * con el alta del paciente, de modo que aqui no hay creacion.
 */
export function obtenerHistoriaClinica(idPaciente, token, senal) {
  return peticion(`/api/pacientes/${idPaciente}/historia-clinica`, {
    token,
    senal,
  })
}

/** Reemplaza el bloque de antecedentes entero (RF-24). Especialista, Recepción o Administración. */
export function actualizarAntecedentes(idPaciente, datos, token) {
  return peticion(`/api/pacientes/${idPaciente}/historia-clinica/antecedentes`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

/** Abre o reemplaza la ficha de evaluación inicial (una por historia). Solo el Especialista. */
export function guardarEvaluacionPodologica(idPaciente, datos, token) {
  return peticion(
    `/api/pacientes/${idPaciente}/historia-clinica/evaluacion-podologica`,
    { metodo: 'PUT', cuerpo: datos, token }
  )
}

/** Listas fijas de antecedentes y de la ficha de evaluación (ADR-097). */
export function obtenerCatalogoHistoria(token, senal) {
  return peticion('/api/historias-clinicas/catalogo', { token, senal })
}
