import { peticion } from '../../lib/clienteHttp.js'

/**
 * API de citas y atenciones (RF-07 a RF-10; RB-25).
 *
 * Crear, modificar, cancelar, reprogramar y registrar la inasistencia exigen
 * Recepcion o Administracion en el backend; registrar la atencion exige
 * Especialista. Aqui no se repite esa comprobacion: si falta, el backend
 * responde `acceso_denegado`.
 */

export function crearCita(datos, token) {
  return peticion('/api/citas', { metodo: 'POST', cuerpo: datos, token })
}

/** Agenda de una sede, con los filtros opcionales de busqueda (RB-07). */
export function buscarCitasPorSede(
  { idSede, idEspecialista, idPaciente, estado, desde, hasta, pagina, tamano },
  token,
  senal
) {
  const parametros = new URLSearchParams()
  parametros.set('idSede', String(idSede))
  if (idEspecialista) parametros.set('idEspecialista', String(idEspecialista))
  if (idPaciente) parametros.set('idPaciente', String(idPaciente))
  if (estado) parametros.set('estado', estado)
  if (desde) parametros.set('desde', desde)
  if (hasta) parametros.set('hasta', hasta)
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))

  return peticion(`/api/citas?${parametros.toString()}`, { token, senal })
}

/** Citas propias del especialista autenticado (RB-25, ADR-041). */
export function buscarCitasPropias(
  { desde, hasta, pagina, tamano },
  token,
  senal
) {
  const parametros = new URLSearchParams()
  if (desde) parametros.set('desde', desde)
  if (hasta) parametros.set('hasta', hasta)
  if (pagina) parametros.set('pagina', String(pagina))
  if (tamano) parametros.set('tamano', String(tamano))

  const consulta = parametros.toString()
  return peticion(`/api/citas/mias${consulta ? `?${consulta}` : ''}`, {
    token,
    senal,
  })
}

export function obtenerCita(id, token, senal) {
  return peticion(`/api/citas/${id}`, { token, senal })
}

/**
 * Recuento de citas del rango por estado (RB-09), para los indicadores de
 * Inicio. Con `idSede`, solo esa sede; sin ella, combina todas las sedes del
 * usuario (todas si es Administrador).
 */
export function obtenerResumenDelDia({ idSede, desde, hasta }, token, senal) {
  const parametros = new URLSearchParams({ desde, hasta })
  if (idSede) parametros.set('idSede', String(idSede))
  return peticion(`/api/citas/resumen-del-dia?${parametros}`, { token, senal })
}

/** Igual que {@link obtenerResumenDelDia}, pero de las citas propias del especialista (RB-25, ADR-041). */
export function obtenerResumenPropioDelDia({ desde, hasta }, token, senal) {
  const parametros = new URLSearchParams({ desde, hasta })
  return peticion(`/api/citas/mias/resumen-del-dia?${parametros}`, {
    token,
    senal,
  })
}

/**
 * Avisos sobre los pacientes con cita hoy en la sede (RB-13): inasistencias
 * recurrentes y ausencia de documentos en la historia clínica. El umbral de
 * inasistencias viaja en la respuesta: lo fija el Administrador en Parámetros.
 */
export function obtenerAvisosDelDia({ idSede, desde, hasta }, token, senal) {
  const parametros = new URLSearchParams({ idSede: String(idSede), desde, hasta })
  return peticion(`/api/citas/avisos-del-dia?${parametros}`, { token, senal })
}

/**
 * Agenda de un especialista en el rango, en todas sus sedes (RB-05), para
 * reprogramar sin agendarle encima (reunion con el cliente del 2026-09-04).
 * Solo Recepcion y Administracion; de las sedes ajenas llega la ocupacion sin
 * paciente (`pacienteVisible` en falso).
 */
export function obtenerAgendaEspecialista({ idEspecialista, desde, hasta }, token, senal) {
  const parametros = new URLSearchParams({ idEspecialista: String(idEspecialista), desde, hasta })
  return peticion(`/api/citas/agenda-especialista?${parametros}`, { token, senal })
}

/** Modificacion o reprogramacion (RF-09): especialista, fecha, hora y duracion. */
export function modificarCita(id, datos, token) {
  return peticion(`/api/citas/${id}`, { metodo: 'PUT', cuerpo: datos, token })
}

/** Asigna un paciente a una franja Disponible, que pasa a Pendiente. */
/**
 * Corre un bloque de citas (reunion del 2026-10-08, ADR-124): las Disponibles
 * y Pendientes del especialista en la sede, desde una hora hasta el final del
 * dia, se mueven `minutos` (negativo, hacia atras). Todas o ninguna; devuelve
 * las citas movidas.
 */
export function correrCitas(datos, token) {
  return peticion('/api/citas/correr', { metodo: 'PUT', cuerpo: datos, token })
}

/** Historial de cambios de la cita con su motivo, el mas reciente primero (ADR-124). */
export function obtenerHistorialCita(id, token, senal) {
  return peticion(`/api/citas/${id}/historial`, { token, senal })
}

export function asignarPaciente(id, idPaciente, token) {
  return peticion(`/api/citas/${id}/asignar`, {
    metodo: 'PUT',
    cuerpo: { idPaciente },
    token,
  })
}

/**
 * Resultado de la llamada al paciente (reunion del 2026-09-04): CONFIRMADO o
 * NO_CONFIRMADO, a mano. Solo Recepcion y Administracion; la cita se atiende igual.
 */
export function registrarConfirmacion(id, confirmacion, token) {
  return peticion(`/api/citas/${id}/confirmacion`, {
    metodo: 'PUT',
    cuerpo: { confirmacion },
    token,
  })
}

export function cancelarCita(id, token) {
  return peticion(`/api/citas/${id}/cancelar`, { metodo: 'PUT', token })
}

/** «Terminar ahora» (ADR-122): el fin pasa al minuto actual y el resto de la franja queda libre. */
/** «En consulta» manual (pedido de la clinica del 2026-12-14). */
export function pasarAConsulta(id, token) {
  return peticion(`/api/citas/${id}/en-consulta`, { metodo: 'PUT', token })
}

export function quitarDeConsulta(id, token) {
  return peticion(`/api/citas/${id}/en-consulta/quitar`, { metodo: 'PUT', token })
}

export function terminarCita(id, token) {
  return peticion(`/api/citas/${id}/terminar`, { metodo: 'PUT', token })
}

/** Inasistencia (RB-11): la observacion es opcional. */
export function marcarNoAsistio(id, observacion, token) {
  return peticion(`/api/citas/${id}/no-asistio`, {
    metodo: 'PUT',
    cuerpo: { observacion: observacion || null },
    token,
  })
}

/** Deshace un «No asistio» marcado por error; solo el mismo dia de la cita (decision del 2026-12-14). */
export function deshacerNoAsistio(id, token) {
  return peticion(`/api/citas/${id}/no-asistio/deshacer`, { metodo: 'PUT', token })
}

/** Registra la atencion y cierra la cita (RF-10). `datos` es el cuerpo completo de Fase 2 (ADR-097). */
export function registrarAtencion(idCita, datos, token) {
  return peticion(`/api/citas/${idCita}/atencion`, {
    metodo: 'POST',
    cuerpo: datos,
    token,
  })
}

/** Corrige una atencion ya registrada (RB-32): solo el especialista de la cita o quien la registro. */
export function editarAtencion(idCita, datos, token) {
  return peticion(`/api/citas/${idCita}/atencion`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

export function obtenerAtencion(idCita, token, senal) {
  return peticion(`/api/citas/${idCita}/atencion`, { token, senal })
}

/** Corrige quien atendio una cita ya atendida (2026-12-16). Devuelve la cita. */
export function corregirEspecialistaDeLaAtencion(idCita, datos, token) {
  return peticion(`/api/citas/${idCita}/atencion/especialista`, {
    metodo: 'PUT',
    cuerpo: datos,
    token,
  })
}

/** `{delPaquete, masUsados}`: ids de procedimientos a ofrecer primero en la atencion (2026-12-16). */
export function obtenerProcedimientosSugeridos(idCita, token, senal) {
  return peticion(`/api/citas/${idCita}/atencion/procedimientos-sugeridos`, { token, senal })
}

/** Especialistas disponibles para elegir, filtrados por sede cuando se indica (RB-05). */
export function listarEspecialistas({ idSede } = {}, token, senal) {
  const parametros = new URLSearchParams()
  if (idSede) parametros.set('idSede', String(idSede))
  const consulta = parametros.toString()
  return peticion(`/api/especialistas${consulta ? `?${consulta}` : ''}`, {
    token,
    senal,
  })
}

/**
 * Cobro de la cita (RF-17; ADR-114): la atencion registrada o el anticipo de
 * Biomecanica, con descuento opcional y motivo. Solo Recepcion y Administracion.
 * `datos` = { metodoPago | partes, descuento, motivoDescuento, precio, productos }.
 * `productos` (2026-12-16): lineas `{idProducto, cantidad}` que se suman al cobro.
 */
/** Productos cobrados junto con la atencion que siguen vigentes (2026-12-16). Caja tambien. */
export function obtenerProductosCobrados(id, token, senal) {
  return peticion(`/api/citas/${id}/pago/productos`, { token, senal })
}

export function registrarPagoCita(id, datos, token) {
  return peticion(`/api/citas/${id}/pago`, {
    metodo: 'POST',
    cuerpo: datos,
    token,
  })
}

/** Anula el pago vigente de la cita con motivo; la cita queda cobrable de nuevo. */
export function anularPagoCita(id, motivo, token) {
  return peticion(`/api/citas/${id}/pago/anular`, {
    metodo: 'PUT',
    cuerpo: { motivo },
    token,
  })
}
