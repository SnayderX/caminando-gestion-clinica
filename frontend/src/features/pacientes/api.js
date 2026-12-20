import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de pacientes (RF-05, RF-06).
 *
 * El alcance por sede lo resuelve el backend en cada llamada (ADR-026): aqui no
 * se filtra nada.
 */

/**
 * Listado y busqueda por un unico texto libre (ADR-069).
 *
 * `idSedeRegistro` acota el listado a los registrados en esa sede; es un
 * filtro elegido por quien consulta, no alcance (ADR-066).
 *
 * `ordenUltimaCita` ("asc"/"desc") ordena por la ultima cita del paciente
 * (RB-18, ADR-033); sin ella, el orden por defecto es por código.
 */
export function buscarPacientes(
  { busqueda, idSedeRegistro, pagina, tamano, ordenUltimaCita },
  token,
  senal
) {
  const parametros = new URLSearchParams()
  if (busqueda) parametros.set('busqueda', busqueda)
  if (idSedeRegistro) parametros.set('idSedeRegistro', String(idSedeRegistro))
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))
  if (ordenUltimaCita) parametros.set('ordenUltimaCita', ordenUltimaCita)

  const consulta = parametros.toString()
  return peticion(`/api/pacientes${consulta ? `?${consulta}` : ''}`, {
    token,
    senal,
  })
}

export function obtenerPaciente(id, token, senal) {
  return peticion(`/api/pacientes/${id}`, { token, senal })
}

/** Alta. El codigo lo genera el backend a partir de la sede (ADR-065). */
export function registrarPaciente(datos, token) {
  return peticion('/api/pacientes', { metodo: 'POST', cuerpo: datos, token })
}

/** Edicion de datos personales. El codigo y la sede no viajan (ADR-067). */
export function actualizarPaciente(id, datos, token) {
  return peticion(`/api/pacientes/${id}`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

/**
 * Marca de paciente problematico (reunion del 2026-09-04): solo Administracion
 * la pone y la quita; el backend lo exige. Con `problematico` en verdadero el
 * motivo es obligatorio.
 */
export function marcarProblematico(id, { problematico, motivo }, token) {
  return peticion(`/api/pacientes/${id}/problematico`, {
    metodo: 'PUT',
    cuerpo: { problematico, motivo: motivo || null },
    token,
  })
}

/** Sedes disponibles para elegir la de registro (ADR-071). */
export function listarSedes(token, senal) {
  return peticion('/api/sedes', { token, senal })
}

/**
 * Citas del paciente, de cualquier sede (RB-06, RB-23, ADR-066): para la
 * pestaña "Citas" de su ficha, que no se restringe por sede igual que el
 * resto de la ficha.
 */
export function listarCitasDePaciente(id, { pagina, tamano } = {}, token, senal) {
  const parametros = new URLSearchParams()
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))
  const consulta = parametros.toString()
  return peticion(`/api/pacientes/${id}/citas${consulta ? `?${consulta}` : ''}`, {
    token,
    senal,
  })
}

/**
 * Historial del sistema anterior del paciente (ADR-129), de la visita mas
 * reciente a la mas antigua. Solo lectura: lo cargo la migracion.
 */
export function listarHistorialAnterior(id, token, senal) {
  return peticion(`/api/pacientes/${id}/historial-anterior`, { token, senal })
}
