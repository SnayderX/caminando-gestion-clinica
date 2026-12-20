/**
 * Reglas de presentacion de citas y atenciones (RB-09, RB-24).
 */

import { edadDesde } from '../pacientes/datosPaciente.js'
import { formatearPrecio } from '../procedimientos/datosProcedimiento.js'

/** Estados oficiales de la cita (RB-09), en el orden en que ocurren. */
export const ESTADOS = [
  { valor: 'DISPONIBLE', etiqueta: 'Disponible', clase: '' },
  // Colores pedidos por la clinica el 2026-12-16: Pendiente rojo, Atendido azul.
  { valor: 'PENDIENTE', etiqueta: 'Pendiente', clase: 'etiqueta--error' },
  { valor: 'ATENDIDO', etiqueta: 'Atendido', clase: 'etiqueta--primaria' },
  { valor: 'CANCELADO', etiqueta: 'Cancelado', clase: '' },
  { valor: 'NO_ASISTIO', etiqueta: 'No asistió', clase: '' },
]

/**
 * Confirmacion de la cita (reunion con el cliente del 2026-09-04). No es un
 * estado de RB-09: la cita sigue Pendiente y se atiende igual. Solo existe en
 * las citas registradas con mas de 7 dias de anticipacion; en el resto es
 * nula. `corta` es la pildora de la tarjeta; `etiqueta`, la del detalle.
 */
export const CONFIRMACIONES = {
  PENDIENTE_CONFIRMACION: {
    etiqueta: 'Pendiente de confirmación',
    corta: 'Por confirmar',
    clase: 'etiqueta--aviso',
  },
  CONFIRMADO: { etiqueta: 'Confirmado', corta: 'Confirmada', clase: 'etiqueta--exito' },
  NO_CONFIRMADO: { etiqueta: 'No confirmado', corta: 'No confirmada', clase: 'etiqueta--error' },
}

/** Solo una cita Pendiente muestra su confirmacion; en las demas ya no dice nada. */
export function confirmacionDe(cita) {
  if (cita.estado !== 'PENDIENTE' || !cita.confirmacion) return null
  return CONFIRMACIONES[cita.confirmacion] ?? null
}

/**
 * Estado del cobro de la cita (ADR-114), tal como lo calcula el backend en
 * `CitaDetalle.estadoCobro`. Siempre con texto: el color solo acompaña.
 */
export const ESTADOS_COBRO = {
  SIN_IMPORTE: { etiqueta: 'Sin importe todavía', clase: '' },
  PENDIENTE_DE_COBRO: {
    etiqueta: 'Pendiente de cobro',
    clase: 'etiqueta--aviso',
  },
  PAGADA: { etiqueta: 'Pagada', clase: 'etiqueta--exito' },
  PAGO_ANULADO: { etiqueta: 'Pago anulado', clase: 'etiqueta--error' },
}

export function etiquetaDeCobro(valor) {
  return ESTADOS_COBRO[valor]?.etiqueta ?? valor ?? '—'
}

export function claseDeCobro(valor) {
  return ESTADOS_COBRO[valor]?.clase ?? ''
}

/**
 * Marca discreta del pago en la tarjeta de la agenda (ADR-114): «Pagada» si
 * la atencion esta cobrada, «Anticipo» si es el anticipo de Biomecanica.
 * Nada si no hay pago vigente: un pago anulado se lee en el detalle.
 */
export function insigniaDePago(cita) {
  const pago = cita.pago
  if (!pago || pago.estado !== 'REGISTRADO') return null
  return pago.tipo === 'ANTICIPO' ? 'Anticipo' : 'Pagada'
}

export function etiquetaDeEstado(valor) {
  return ESTADOS.find((estado) => estado.valor === valor)?.etiqueta ?? valor
}

export function claseDeEstado(valor) {
  return ESTADOS.find((estado) => estado.valor === valor)?.clase ?? ''
}

/**
 * Situaciones de una Pendiente que no son estados de RB-09. «En consulta» la
 * marcan a mano Recepcion o el especialista (pedido de la clinica del
 * 2026-12-14): no depende de la hora ni de la confirmacion, y dura hasta
 * registrar la atencion. «Sin registrar» si se deduce de la hora: su fin ya
 * paso sin atencion registrada.
 */
export const SITUACIONES = {
  EN_CONSULTA: { valor: 'EN_CONSULTA', etiqueta: 'En consulta', clase: 'etiqueta--aviso' },
  SIN_REGISTRAR: { valor: 'SIN_REGISTRAR', etiqueta: 'Pasó sin registrar', clase: 'etiqueta--error' },
}

export function estaEnConsulta(cita) {
  return cita.estado === 'PENDIENTE' && Boolean(cita.enConsultaDesde)
}

export function estaSinRegistrar(cita, ahora) {
  return cita.estado === 'PENDIENTE' && new Date(cita.fechaHoraFin).getTime() <= ahora
}

/**
 * Si la cita esta en curso y se puede «Terminar ahora» (reunion con el
 * cliente del 2026-10-08, ADR-122): Pendiente o ya Atendida, empezada y sin
 * acabar. El backend vuelve a comprobarlo con su hora.
 */
export function sePuedeTerminar(cita, ahora) {
  return (
    (cita.estado === 'PENDIENTE' || cita.estado === 'ATENDIDO') &&
    new Date(cita.fechaHoraInicio).getTime() < ahora &&
    ahora < new Date(cita.fechaHoraFin).getTime()
  )
}

/** El color de la fila o la tarjeta: el de la situacion, o verde si la Pendiente esta confirmada. */
export function tonoDe(situacion) {
  return situacion.tono ?? situacion.valor.toLowerCase()
}

/** Como se muestra la cita ahora mismo: su estado oficial o la situacion deducida de la hora. */
export function situacionDe(cita, ahora) {
  if (estaEnConsulta(cita)) return SITUACIONES.EN_CONSULTA
  if (estaSinRegistrar(cita, ahora)) return SITUACIONES.SIN_REGISTRAR
  // Una sola etiqueta por cita (pedido de la clinica del 2026-12-14): la
  // Pendiente confirmada dice «Confirmado»; por confirmar o «No confirmado»,
  // «Pendiente». Sigue siendo Pendiente (valor), pero en verde (`tono`,
  // pedido de la clinica del 2026-12-16).
  if (cita.estado === 'PENDIENTE' && cita.confirmacion === 'CONFIRMADO') {
    return { valor: 'PENDIENTE', tono: 'confirmado', etiqueta: 'Confirmado', clase: CONFIRMACIONES.CONFIRMADO.clase }
  }
  return {
    valor: cita.estado,
    etiqueta: etiquetaDeEstado(cita.estado),
    clase: claseDeEstado(cita.estado),
  }
}

/** La cita que el especialista esta atendiendo, si alguna se paso a consulta. */
export function citaEnConsulta(citas) {
  return citas.find((cita) => estaEnConsulta(cita)) ?? null
}

/** Nombre del especialista, que sale de su usuario (ADR-089, ADR-090). */
/**
 * Cita de «cualquier podologo», sin especialista asignado (decision del
 * 2026-12-10): la toma el que la atiende. En la agenda tiene su propia
 * columna, con este especialista ficticio.
 */
export const SIN_ASIGNAR = {
  id: 'sin-asignar',
  nombre: 'Sin asignar',
  especialidades: ['Cualquier podólogo'],
  activo: true,
  sinAsignar: true,
}

/** Id del especialista de la cita, o el de {@link SIN_ASIGNAR} si no tiene. */
export function idEspecialistaDe(cita) {
  return cita.especialista?.id ?? SIN_ASIGNAR.id
}

export function nombreEspecialista(especialista) {
  if (especialista == null) return SIN_ASIGNAR.nombre
  return especialista.nombre ?? `Especialista #${especialista.id ?? '—'}`
}

/** Iniciales para el avatar de la columna. */
export function inicialesDe(nombre) {
  return (nombre ?? '?')
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((parte) => parte[0])
    .join('')
    .toUpperCase()
}

/** Nombre del paciente para pantalla, o aviso de que la franja sigue disponible. */
/**
 * Cita de un paciente de otro grupo de sedes (ADR-127): llega sin paciente,
 * motivo ni pago, y solo sirve para ver que el especialista esta ocupado. Pasa
 * con las de Biomecanica de otra sede (ADR-106). No se abre ni se mueve.
 */
export function esOcupacion(cita) {
  return cita?.pacienteVisible === false
}

/** Quien ocupa la cita: el paciente, o «Ocupado» si es de otro grupo (ADR-127). */
export function quienDeLaCita(cita) {
  return esOcupacion(cita) ? 'Ocupado' : nombrePaciente(cita.paciente)
}

export function nombrePaciente(paciente) {
  if (!paciente) return 'Sin paciente asignado'
  return (
    [paciente.nombres, paciente.apellidos].filter(Boolean).join(' ') ||
    paciente.codigo
  )
}

/**
 * Segunda linea de la tarjeta de la cita (reunion con el cliente del
 * 2026-09-04): celular y edad del paciente, para llamarlo y reconocerlo.
 * Nula si no se conoce ninguno. El codigo de archivo fisico (la etiqueta del
 * folder) va junto al nombre, de su mismo tamaño (pedido del 2026-12-14).
 */
export function contactoPaciente(paciente) {
  if (!paciente) return null
  const edad = edadDesde(paciente.fechaNacimiento)
  const partes = [paciente.celular, edad !== null && `${edad} años`].filter(Boolean)
  return partes.length > 0 ? partes.join(' · ') : null
}

/** Fecha y hora legibles en formato local, para el listado y el detalle. */
export function formatearFechaHora(instante) {
  if (!instante) return '—'
  return new Date(instante).toLocaleString('es-PE', {
    dateStyle: 'medium',
    timeStyle: 'short',
  })
}

/** Convierte el valor de un `<input type="datetime-local">` al instante ISO que espera la API. */
export function localAIso(valorLocal) {
  if (!valorLocal) return null
  const fecha = new Date(valorLocal)
  return Number.isNaN(fecha.getTime()) ? null : fecha.toISOString()
}

/** Convierte un instante ISO de la API al valor que entiende un `<input type="datetime-local">`. */
export function isoALocal(instante) {
  if (!instante) return ''
  const fecha = new Date(instante)
  const desplazada = new Date(
    fecha.getTime() - fecha.getTimezoneOffset() * 60000
  )
  return desplazada.toISOString().slice(0, 16)
}

// --- Rejilla de la agenda del dia -------------------------------------------

/** Alto de una hora en la rejilla: 2,4 px por minuto, para que la tarjeta de 30 minutos tenga tres lineas holgadas. */
export const ALTO_HORA = 144
export const PX_POR_MINUTO = ALTO_HORA / 60

/** Alto de la cabecera de cada columna; es el padding-top de .rejilla__horas en citas.css. */
export const ALTO_CABECERA = 72

/** Un bloque corto no admite cuatro lineas: se pinta en version compacta. */
export const MINUTOS_COMPACTO = 30

/** Por debajo de media hora solo cabe una linea: el estado va junto al nombre. */
export const MINUTOS_BREVE = 30

/**
 * Densidad de la rejilla, a eleccion de quien mira: «comoda» es la de
 * siempre (tres lineas holgadas en media hora); «compacta» mete el dia en
 * menos alto, a costa de que las citas cortas muestren una linea. Cada una
 * dice desde cuantos minutos un bloque se pinta compacto (dos lineas) o
 * breve (una).
 */
export const DENSIDADES = {
  comoda: { altoHora: ALTO_HORA, minutosCompacto: MINUTOS_COMPACTO, minutosBreve: MINUTOS_BREVE },
  // 100 px por hora: la cita de media hora mide 45 px y sigue siendo pulsable (44 px minimo).
  compacta: { altoHora: 100, minutosCompacto: 60, minutosBreve: 45 },
}

export function geometriaDe(densidad) {
  const base = DENSIDADES[densidad] ?? DENSIDADES.comoda
  return { ...base, pxPorMinuto: base.altoHora / 60 }
}

/** Fecha de hoy en formato `YYYY-MM-DD`, en la zona del navegador. */
export function hoyLocal() {
  const ahora = new Date()
  const desplazada = new Date(ahora.getTime() - ahora.getTimezoneOffset() * 60000)
  return desplazada.toISOString().slice(0, 10)
}

/** Dia `YYYY-MM-DD` de un instante, en la zona del navegador. */
export function diaLocalDe(instante) {
  const fecha = new Date(instante)
  return new Date(fecha.getTime() - fecha.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

export function sumarDias(fecha, dias) {
  const referencia = new Date(`${fecha}T12:00:00`)
  referencia.setDate(referencia.getDate() + dias)
  const desplazada = new Date(
    referencia.getTime() - referencia.getTimezoneOffset() * 60000
  )
  return desplazada.toISOString().slice(0, 10)
}

/** Los dos extremos del dia como instantes ISO, que es lo que espera la API. */
export function inicioDelDia(fecha) {
  return new Date(`${fecha}T00:00:00`).toISOString()
}

export function finDelDia(fecha) {
  return new Date(`${fecha}T23:59:59.999`).toISOString()
}

/** Minutos transcurridos desde la medianoche local. Ubica el bloque en la rejilla. */
export function minutosDelDia(instante) {
  const fecha = new Date(instante)
  return fecha.getHours() * 60 + fecha.getMinutes()
}

/**
 * Hora de 12 horas con a. m. / p. m. (pedido de la clinica del 2026-12-14),
 * como la que ya da `formatearFechaHora`: «9:40 a. m.», «12:00 p. m.».
 * Escrita a mano y no con toLocaleTimeString para que el texto sea el mismo
 * en todos los navegadores. Solo para mostrar: los campos de hora siguen
 * con «HH:MM» (`horaDeMinutos`).
 */
export function horaAmPm(horas, minutos = 0) {
  const sufijo = horas % 24 < 12 ? 'a. m.' : 'p. m.'
  const doce = horas % 12 === 0 ? 12 : horas % 12
  return `${doce}:${String(minutos).padStart(2, '0')} ${sufijo}`
}

/** La hora de un instante en la zona del navegador, para mostrar: «9:40 a. m.». */
export function horaCorta(instante) {
  const fecha = new Date(instante)
  return horaAmPm(fecha.getHours(), fecha.getMinutes())
}

/** Minutos del dia a hora para mostrar: 580 → «9:40 a. m.». */
export function horaLegible(minutos) {
  return horaAmPm(Math.floor(minutos / 60), minutos % 60)
}

/** «Viernes 30 de agosto», para la cabecera de la agenda. */
export function fechaLarga(fecha) {
  const texto = new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  })
  return texto.charAt(0).toUpperCase() + texto.slice(1)
}

/** «Viernes 30 de agosto de 2026», para la cabecera de Inicio. */
export function fechaCompleta(fecha) {
  const texto = new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  })
  return texto.charAt(0).toUpperCase() + texto.slice(1)
}

/**
 * Citas Pendientes que todavia no empiezan, de mas cercana a mas lejana.
 * Sirve tanto para "Siguiente" en la Agenda (el primer elemento) como para
 * "Proximas citas" en Inicio (los primeros cinco): la misma regla en un solo
 * lugar.
 */
export function proximasPendientes(citas, ahora) {
  return citas
    .filter(
      (cita) =>
        cita.estado === 'PENDIENTE' &&
        new Date(cita.fechaHoraInicio).getTime() >= ahora
    )
    .sort((a, b) => new Date(a.fechaHoraInicio) - new Date(b.fechaHoraInicio))
}

/**
 * Si la cita ocupa su franja y nadie puede agendar encima (ADR-084). No la
 * ocupan (reunion con el cliente del 2026-10-08, ADR-121) la cancelada, la
 * que no asistio y la que quedo sin registrar. La no confirmada si ocupa
 * desde el 2026-12-12 (ampliacion de ADR-121): dos citas futuras no se cruzan.
 * Es la misma regla que valida el backend.
 */
export function ocupaSuFranja(cita, ahora = Date.now()) {
  if (cita.estado === 'CANCELADO' || cita.estado === 'NO_ASISTIO') return false
  return !estaSinRegistrar(cita, ahora)
}

/**
 * Si la agenda dibuja la franja de la cita como tomada: ademas de las que la
 * ocupan, la que quedo sin registrar (pedido de la clinica del 2026-12-14:
 * verla tambien como «Libre» parecia duplicada; casi siempre el paciente
 * vino y falta registrar). No ofrece hueco «Libre» ni cuenta como horas
 * libres. Solo cambia lo que se muestra: agendar encima sigue la regla de
 * `ocupaSuFranja`, la misma del backend.
 */
export function tomaSuFranjaEnLaAgenda(cita, ahora = Date.now()) {
  return ocupaSuFranja(cita, ahora) || estaSinRegistrar(cita, ahora)
}

/**
 * Cuanto del dia mostrado tiene ocupado un especialista: los minutos de sus
 * citas que ocupan su franja (`ocupaSuFranja`, sin contar las Libres), sobre
 * la franja horaria de la rejilla. Es una lectura de la pantalla, no un
 * horario de trabajo: el sistema no guarda horarios.
 */
export function ocupacionDe(citas, franja, ahora = Date.now()) {
  const total = (franja.hasta - franja.desde) * 60
  const ocupados = citas
    .filter((cita) => cita.estado !== 'DISPONIBLE' && tomaSuFranjaEnLaAgenda(cita, ahora))
    .reduce((suma, cita) => suma + cita.duracionMinutos, 0)
  const minutos = Math.min(ocupados, total)
  return {
    porcentaje: total > 0 ? Math.round((minutos / total) * 100) : 0,
    minutosLibres: Math.max(0, total - minutos),
  }
}

/** «6 h», «6 h 30 min», «45 min». */
export function duracionLegible(minutos) {
  const horas = Math.floor(minutos / 60)
  const resto = minutos % 60
  if (horas === 0) return `${resto} min`
  return resto === 0 ? `${horas} h` : `${horas} h ${resto} min`
}

/**
 * Si el intervalo [inicio, fin) se cruza con alguna cita del especialista
 * que ocupa su franja (`ocupaSuFranja`). Es un aviso anticipado en "Nueva
 * cita"; el backend vuelve a validarlo al crear o reprogramar.
 */
export function seCruzaConAlgunaCita(citas, idEspecialista, inicioIso, finIso, ahora = Date.now()) {
  const inicio = new Date(inicioIso).getTime()
  const fin = new Date(finIso).getTime()
  if (Number.isNaN(inicio) || Number.isNaN(fin)) return false

  return citas.some((cita) => {
    if (cita.especialista?.id !== idEspecialista || !ocupaSuFranja(cita, ahora)) {
      return false
    }
    const cInicio = new Date(cita.fechaHoraInicio).getTime()
    const cFin = new Date(cita.fechaHoraFin).getTime()
    return cInicio < fin && cFin > inicio
  })
}

/**
 * Citas de la agenda del especialista que chocan con [inicio, fin), sin
 * contar las que no ocupan su franja (`ocupaSuFranja`) ni la propia cita que
 * se esta reprogramando. Es el aviso de disponibilidad al reprogramar
 * (reunion con el cliente del 2026-09-04): «disponible» es no tener otra cita
 * solapada, en ninguna sede; no hay horario de trabajo por especialista. El
 * backend vuelve a validarlo.
 */
export function citasQueSeCruzan(citas, inicioIso, finIso, idExcluida = null, ahora = Date.now()) {
  const inicio = new Date(inicioIso).getTime()
  const fin = new Date(finIso).getTime()
  if (Number.isNaN(inicio) || Number.isNaN(fin) || fin <= inicio) return []

  return citas.filter((cita) => {
    if (!ocupaSuFranja(cita, ahora)) return false
    if (idExcluida != null && String(cita.id) === String(idExcluida)) return false
    const cInicio = new Date(cita.fechaHoraInicio).getTime()
    const cFin = new Date(cita.fechaHoraFin).getTime()
    return cInicio < fin && cFin > inicio
  })
}

/**
 * Horario de la clinica que dibuja la agenda: de 08:00 a 22:00 (ampliado el
 * 2026-12-14; antes cerraba a las 19:00). El backend no lo exige: una cita
 * fuera de el se puede escribir a mano y la franja se ensancha para mostrarla.
 */
export const HORA_APERTURA = 8
export const HORA_CIERRE = 22

/** «08:00 a 22:00», para los avisos que citan el horario. */
export const HORARIO_LEGIBLE = `${horaAmPm(HORA_APERTURA)} a ${horaAmPm(HORA_CIERRE)}`

/**
 * Franja horaria que hay que dibujar.
 *
 * Se parte del horario de la clinica y se amplia si alguna cita cae fuera: una
 * cita a las siete de la manana no puede quedar invisible.
 */
export function franjaHoraria(citas) {
  let desde = HORA_APERTURA
  let hasta = HORA_CIERRE
  for (const cita of citas) {
    desde = Math.min(desde, Math.floor(minutosDelDia(cita.fechaHoraInicio) / 60))
    hasta = Math.max(hasta, Math.ceil(minutosDelDia(cita.fechaHoraFin) / 60))
  }
  return { desde, hasta: Math.max(hasta, desde + 1) }
}

/** Duracion propuesta al agendar desde un hueco (reunion con el cliente del 2026-10-08). */
export const MINUTOS_HUECO = 60

/**
 * Turnos fijos de Biomecanica (pedido de la clinica del 2026-12-17): espacios
 * de 40 minutos desde las 8:20 (8:20, 9:00, 9:40, 10:20...) hasta el cierre,
 * con una pausa de 13:00 a 15:20 (2026-12-18): el ultimo turno de la manana
 * es el de 12:20 y la tarde sigue desde las 15:20.
 */
export const TURNOS_BIOMECANICA = {
  desde: 8 * 60 + 20,
  minutos: 40,
  pausa: { desde: 13 * 60, hasta: 15 * 60 + 20 },
}

/**
 * Turnos del especialista, o null si agenda en huecos libres como siempre.
 * Los tiene quien solo ejerce Biomecanica; si ademas ejerce otra
 * especialidad, su agenda sigue como la de los demas.
 */
export function turnosDe(especialista) {
  const especialidades = especialista?.especialidades ?? []
  return especialidades.length > 0 && especialidades.every((una) => una === 'Biomecánica')
    ? TURNOS_BIOMECANICA
    : null
}

/**
 * Pausa de las demas especialidades (pedido de la clinica del 2026-12-19): de
 * 13:00 a 15:00 no se ofrece hueco. Como los turnos, es una sugerencia: la
 * hora se puede escribir a mano.
 */
export const PAUSA_GENERAL = { desde: 13 * 60, hasta: 15 * 60 }

/** La pausa del especialista: la de sus turnos, o la general. */
export function pausaDe(especialista) {
  return turnosDe(especialista)?.pausa ?? PAUSA_GENERAL
}

/**
 * Inicio (minuto del dia) de cada turno que cabe entero entre `desde` y
 * `hasta`. Un turno que tocaria la pausa no se da: el siguiente empieza
 * cuando la pausa termina.
 */
function iniciosDeTurnos(turnos, desde, hasta) {
  const { pausa } = turnos
  const inicios = []
  let inicio = turnos.desde
  while (inicio + turnos.minutos <= hasta) {
    if (pausa && inicio < pausa.hasta && inicio + turnos.minutos > pausa.desde) {
      inicio = pausa.hasta
      continue
    }
    if (inicio >= desde) inicios.push(inicio)
    inicio += turnos.minutos
  }
  return inicios
}

/** Un trozo libre mas corto no se ofrece: no cabe una cita ni se puede pulsar. */
export const MINUTOS_HUECO_MINIMO = 15

/**
 * Huecos para agendar dentro de la hora `hora` de la columna de un
 * especialista: lo que queda de [hora:00, hora+1:00) sin una cita que tome
 * su franja (`tomaSuFranjaEnLaAgenda`: tampoco la que quedo sin registrar). Cada hueco dice a que minuto del dia empieza y
 * cuanto dura la cita que propone: una hora, o menos si la siguiente cita
 * ocupada empieza antes (la atencion de 8:00 que termino a las 8:30 deja un
 * hueco de 8:30 con 30 minutos hasta la de las 9:00). La pausa de 13:00 a
 * 15:00 (`PAUSA_GENERAL`) cuenta como ocupada.
 */
export function huecosDeLaHora(citas, hora, ahora = Date.now(), turnos = null) {
  const ocupadas = citas
    .filter((cita) => tomaSuFranjaEnLaAgenda(cita, ahora))
    .map((cita) => {
      const inicio = minutosDelDia(cita.fechaHoraInicio)
      return { inicio, fin: inicio + cita.duracionMinutos }
    })

  // Con turnos fijos (Biomecanica, 2026-12-17): los que empiezan en esta hora
  // y estan enteros libres; uno puede terminar en la hora siguiente.
  if (turnos) {
    return iniciosDeTurnos(turnos, hora * 60, HORA_CIERRE * 60)
      .filter((inicio) => inicio < hora * 60 + 60)
      .map((inicio) => ({ inicio, fin: inicio + turnos.minutos, duracionMinutos: turnos.minutos }))
      .filter((turno) => !ocupadas.some((o) => o.inicio < turno.fin && o.fin > turno.inicio))
  }

  ocupadas.push({ inicio: PAUSA_GENERAL.desde, fin: PAUSA_GENERAL.hasta })
  let libres = [{ inicio: hora * 60, fin: hora * 60 + 60 }]
  for (const ocupada of ocupadas) {
    libres = libres.flatMap((libre) => {
      if (ocupada.fin <= libre.inicio || ocupada.inicio >= libre.fin) return [libre]
      const trozos = []
      if (ocupada.inicio > libre.inicio) trozos.push({ inicio: libre.inicio, fin: ocupada.inicio })
      if (ocupada.fin < libre.fin) trozos.push({ inicio: ocupada.fin, fin: libre.fin })
      return trozos
    })
  }

  return libres
    .filter((libre) => libre.fin - libre.inicio >= MINUTOS_HUECO_MINIMO)
    .map((libre) => {
      const siguiente = Math.min(
        ...ocupadas.filter((o) => o.inicio >= libre.inicio).map((o) => o.inicio)
      )
      return {
        inicio: libre.inicio,
        fin: libre.fin,
        duracionMinutos: Math.min(MINUTOS_HUECO, siguiente - libre.inicio),
      }
    })
}

/** Cada cuanto se proponen horas de inicio en "Nueva cita": en punto y a la media. */
export const MINUTOS_ENTRE_SUGERENCIAS = 30

/**
 * Horas de inicio (minutos del dia) en que cabe una cita de `duracion`
 * minutos sin cruzarse con ninguna cita que ocupe su franja
 * (`ocupaSuFranja`): las en punto y a la media de la franja, y el final de
 * cada cita ocupada, para no dejar huecos sueltos. Nada antes de
 * `desdeMinuto` (hoy, la hora que ya paso) ni que termine fuera de la franja.
 *
 * Con `turnos` (Biomecanica, `turnosDe`) solo los inicios de sus turnos; sin
 * ellos, ninguna que toque la pausa de 13:00 a 15:00 (`PAUSA_GENERAL`).
 *
 * Son sugerencias para pulsar: la hora se puede escribir a mano igual y el
 * backend es quien valida el solapamiento. El sistema no guarda horarios de
 * trabajo, asi que la franja es la misma que dibuja la Agenda.
 */
export function horasLibres(citas, duracion, franja, desdeMinuto = 0, ahora = Date.now(), turnos = null) {
  const minutos = Number(duracion)
  if (!(minutos > 0)) return []
  const ocupadas = citas
    .filter((cita) => ocupaSuFranja(cita, ahora))
    .map((cita) => {
      const inicio = minutosDelDia(cita.fechaHoraInicio)
      return { inicio, fin: inicio + cita.duracionMinutos }
    })

  if (!turnos) ocupadas.push({ inicio: PAUSA_GENERAL.desde, fin: PAUSA_GENERAL.hasta })

  const desde = franja.desde * 60
  const hasta = franja.hasta * 60
  // Con turnos fijos (Biomecanica, 2026-12-17) solo se proponen sus inicios.
  const candidatas = new Set(turnos ? iniciosDeTurnos(turnos, desde, hasta) : ocupadas.map((ocupada) => ocupada.fin))
  if (!turnos) {
    for (let minuto = desde; minuto < hasta; minuto += MINUTOS_ENTRE_SUGERENCIAS) candidatas.add(minuto)
  }

  return [...candidatas]
    .filter(
      (inicio) =>
        inicio >= Math.max(desde, desdeMinuto) &&
        inicio + minutos <= hasta &&
        !ocupadas.some((ocupada) => ocupada.inicio < inicio + minutos && ocupada.fin > inicio)
    )
    .sort((a, b) => a - b)
}

/** "08:30" a partir de los minutos del dia. */
export function horaDeMinutos(minutos) {
  return `${String(Math.floor(minutos / 60)).padStart(2, '0')}:${String(minutos % 60).padStart(2, '0')}`
}

/**
 * Reparte en columnas las citas que se cruzan en el tiempo.
 *
 * El backend impide que un especialista tenga dos citas solapadas (ADR-084),
 * pero solo entre las no canceladas: una cancelada y su reemplazo si pueden
 * coincidir. Sin este reparto, una taparia a la otra.
 */
export function repartirSolapes(citas) {
  const ordenadas = [...citas].sort(
    (a, b) => new Date(a.fechaHoraInicio) - new Date(b.fechaHoraInicio)
  )
  const colocadas = []
  let grupo = []
  let finDelGrupo = -Infinity

  const cerrarGrupo = () => {
    const columnas = []
    for (const cita of grupo) {
      const inicio = minutosDelDia(cita.fechaHoraInicio)
      let indice = columnas.findIndex((finalizaEn) => finalizaEn <= inicio)
      if (indice === -1) indice = columnas.length
      columnas[indice] = minutosDelDia(cita.fechaHoraFin)
      colocadas.push({ cita, columna: indice, deTotal: 0, grupo: grupo.length })
    }
    const total = columnas.length
    for (let i = colocadas.length - grupo.length; i < colocadas.length; i += 1) {
      colocadas[i].deTotal = total
    }
    grupo = []
    finDelGrupo = -Infinity
  }

  for (const cita of ordenadas) {
    const inicio = minutosDelDia(cita.fechaHoraInicio)
    if (grupo.length > 0 && inicio >= finDelGrupo) cerrarGrupo()
    grupo.push(cita)
    finDelGrupo = Math.max(finDelGrupo, minutosDelDia(cita.fechaHoraFin))
  }
  if (grupo.length > 0) cerrarGrupo()

  return colocadas
}

/**
 * El aviso de un horario ocupado, en el centro de la pantalla (2026-12-12).
 * Desde el 2026-12-15 pide confirmar: la cita se puede registrar igual,
 * cruzada, y la agenda la pinta en rojo. Dice con que citas se cruza; de un
 * paciente que no se ve, solo «Ocupado». Si no se conocen los cruces (los
 * detecto el backend), solo el mensaje.
 */
export function avisoDeCruce(especialista, cruces = []) {
  const quien = especialista ? nombreEspecialista(especialista) : 'El especialista'
  return {
    titulo: 'Esta cita se cruza con otra',
    mensaje: `${quien} ya tiene ${cruces.length > 1 ? 'otras citas' : 'otra cita'} en ese horario. ¿Registrarla igual? En la agenda se verán en rojo.`,
    detalles: cruces.map(
      (cita) =>
        `${horaCorta(cita.fechaHoraInicio)} – ${horaCorta(cita.fechaHoraFin)} · ${quienDeLaCita(cita)}`
    ),
    accion: 'Registrar igual',
    textoVolver: 'Elegir otra hora',
    peligro: true,
  }
}

/** Los estados de una cita que cuenta para un cruce: la que espera y la atendida. */
const ESTADOS_QUE_SE_CRUZAN = new Set(['PENDIENTE', 'ATENDIDO'])

/**
 * Ids de las citas cruzadas (pedido de la clinica del 2026-12-15): dos o mas
 * citas vigentes del mismo especialista que se superponen. No cuentan la
 * cancelada, la que no asistio ni la que quedo sin registrar (ADR-121: ahi
 * se agenda encima a proposito), ni una franja libre.
 */
export function idsDeCitasCruzadas(citas, ahora = Date.now()) {
  const vigentes = citas.filter(
    (cita) => cita.especialista?.id != null && ESTADOS_QUE_SE_CRUZAN.has(cita.estado) && ocupaSuFranja(cita, ahora)
  )
  const ids = new Set()
  vigentes.forEach((una, indice) => {
    for (const otra of vigentes.slice(indice + 1)) {
      if (String(una.especialista.id) !== String(otra.especialista.id)) continue
      const seSuperponen =
        new Date(una.fechaHoraInicio) < new Date(otra.fechaHoraFin) &&
        new Date(otra.fechaHoraInicio) < new Date(una.fechaHoraFin)
      if (seSuperponen) {
        ids.add(una.id)
        ids.add(otra.id)
      }
    }
  })
  return ids
}

/**
 * Lo que se escribe en el campo de hora, como `HH:MM` de 24 horas; nulo si
 * no se entiende (pedido del 2026-12-12). Admite «10:30», «10.30», «10h30»,
 * «1030», «930», «9» y la tarde con «pm»: «3 pm», «3:30 p.m.».
 */
export function interpretarHora(texto) {
  const limpio = String(texto ?? '').trim().toLowerCase().replace(/\s+/g, '')
  if (!limpio) return null
  const sufijo = limpio.match(/(a|p)\.?m?\.?$/)
  const cuerpo = sufijo ? limpio.slice(0, sufijo.index) : limpio
  let horas
  let minutos
  const separado = cuerpo.match(/^(\d{1,2})[:.h](\d{1,2})$/)
  if (separado) {
    horas = Number(separado[1])
    minutos = Number(separado[2])
    if (separado[2].length === 1) minutos *= 10
  } else if (/^\d{1,4}$/.test(cuerpo)) {
    horas = Number(cuerpo.length <= 2 ? cuerpo : cuerpo.slice(0, cuerpo.length - 2))
    minutos = cuerpo.length <= 2 ? 0 : Number(cuerpo.slice(-2))
  } else {
    return null
  }
  if (sufijo) {
    if (horas < 1 || horas > 12) return null
    if (sufijo[1] === 'p' && horas < 12) horas += 12
    if (sufijo[1] === 'a' && horas === 12) horas = 0
  }
  if (horas > 23 || minutos > 59) return null
  return `${String(horas).padStart(2, '0')}:${String(minutos).padStart(2, '0')}`
}

/**
 * La hora escrita con el selector a. m./p. m. al lado (pedido de la clinica
 * del 2026-12-15). Si el texto ya dice a. m./p. m. o es de 24 horas (13:00,
 * 00:30), manda el texto; si es de 1 a 12, manda el selector: «3:00» con
 * p. m. son las 15:00 y «12:30» con a. m., las 00:30.
 */
export function interpretarHoraConPeriodo(texto, periodo) {
  const hora = interpretarHora(texto)
  if (!hora) return null
  const conSufijo = /(a|p)\.?m?\.?$/i.test(String(texto).trim().replace(/\s+/g, ''))
  const horas = Number(hora.slice(0, 2))
  if (conSufijo || horas === 0 || horas > 12) return hora
  const enDoce = (horas % 12) + (periodo === 'pm' ? 12 : 0)
  return `${String(enDoce).padStart(2, '0')}:${hora.slice(3)}`
}

/** «15:30» → «3:30», para el campo de hora con su a. m./p. m. aparte. */
export function horaEnDoce(hhmm) {
  if (!hhmm) return ''
  const horas = Number(hhmm.slice(0, 2))
  return `${horas % 12 || 12}:${hhmm.slice(3, 5)}`
}

/** «15:30» → 'pm'; sin hora, nulo. */
export function periodoDe(hhmm) {
  if (!hhmm) return null
  return Number(hhmm.slice(0, 2)) >= 12 ? 'pm' : 'am'
}

/**
 * Codigo de archivo del paciente para la cita (pedido de la clinica del
 * 2026-12-14): el correlativo es de su sede de registro, asi que si la cita
 * es en otra sede del grupo se dice de cual, «Q-2 (AM)». Sin eso, en Kids un
 * paciente de America parecia un Q-2 mas de Kids.
 */
export function archivoDe(paciente, idSedeCita) {
  if (!paciente?.codigoArchivo) return null
  const sede = paciente.sedeRegistro
  if (sede?.codigo && idSedeCita != null && String(sede.id) !== String(idSedeCita)) {
    return `${paciente.codigoArchivo} (${sede.codigo})`
  }
  return paciente.codigoArchivo
}

/**
 * «De S/ 60.00 a S/ 75.00» si Recepcion cambio el precio al cobrar, sin
 * motivo (pedido de la clinica del 2026-12-15); nulo si no.
 */
export function precioCambiado(pago) {
  if (!pago || pago.motivoDescuento || !Number(pago.descuento)) return null
  return `De ${formatearPrecio(pago.importeOriginal)} a ${formatearPrecio(pago.monto)}`
}

/**
 * Numero de cada cita dentro de su hora (pedido de la clinica: 2026-12-15 una
 * cuenta por dia; 2026-12-16 vuelve a empezar en 1 cada hora): de 8 a 9 son
 * 1, 2, 3...; de 9 a 10, otra vez 1, 2, 3... La hora es la de inicio. Cuenta
 * entre todos los especialistas que se ven; a la misma hora, en el orden de
 * la vista Filas (por especialista). No cuentan la franja libre ni la
 * cancelada; si la que no asistio y la atendida.
 */
export function numerarCitasDelDia(citas) {
  const numeradas = citas
    .filter((cita) => cita.estado !== 'DISPONIBLE' && cita.estado !== 'CANCELADO')
    .sort(
      (a, b) =>
        new Date(a.fechaHoraInicio) - new Date(b.fechaHoraInicio) ||
        nombreEspecialista(a.especialista).localeCompare(nombreEspecialista(b.especialista)) ||
        a.id - b.id
    )
  const numeros = new Map()
  let horaAnterior = null
  let numero = 0
  for (const cita of numeradas) {
    const inicio = new Date(cita.fechaHoraInicio)
    const hora = `${diaLocalDe(cita.fechaHoraInicio)} ${inicio.getHours()}`
    numero = hora === horaAnterior ? numero + 1 : 1
    horaAnterior = hora
    numeros.set(cita.id, numero)
  }
  return numeros
}

// --- En que va la cita (2026-12-16) -------------------------------------------

/**
 * Titulo de la cita: el dia una sola vez y el horario, «Miércoles, 16 de
 * diciembre · 9:00 a. m. – 9:30 a. m.». Repetir la fecha a los dos lados del
 * guion costaba leerlo. Si cruzara la medianoche, cada extremo con su fecha.
 */
export function tituloDeCita(cita) {
  const dia = diaLocalDe(cita.fechaHoraInicio)
  if (dia !== diaLocalDe(cita.fechaHoraFin)) {
    return `${formatearFechaHora(cita.fechaHoraInicio)} – ${formatearFechaHora(cita.fechaHoraFin)}`
  }
  return `${fechaLarga(dia)} · ${horaCorta(cita.fechaHoraInicio)} – ${horaCorta(cita.fechaHoraFin)}`
}

/**
 * Quien da cada paso, tal como lo permite la pantalla: Recepcion y
 * Administracion gestionan la agenda y cobran; el especialista pasa a
 * consulta y registra su atencion (Recepcion puede hacerlo en su nombre).
 */
export const QUIEN = {
  recepcion: 'Recepción',
  especialista: 'El especialista',
}

/**
 * En que va la cita y que toca ahora, para quien recien empieza a usar el
 * sistema (pedido del 2026-12-16). No anade reglas: lee el estado, la
 * confirmacion, la consulta y el cobro que la cita ya trae. Nulo si la cita
 * no sigue ningun recorrido: franja libre, cancelada o no asistio.
 *
 * @returns {{pasos: {clave, texto, detalle, hecho}[], actual: string|null,
 *     siguiente: {texto: string, quien: string[]}}|null}
 */
export function recorridoDe(cita, ahora) {
  if (cita.estado !== 'PENDIENTE' && cita.estado !== 'ATENDIDO') return null
  const atendida = cita.estado === 'ATENDIDO'
  const pagada = cita.estadoCobro === 'PAGADA'
  const sinCobro = atendida && cita.estadoCobro === 'SIN_IMPORTE'
  const confirmacion =
    {
      CONFIRMADO: 'Confirmada por teléfono',
      NO_CONFIRMADO: 'No se pudo confirmar',
    }[cita.confirmacion] ?? 'Falta confirmar por teléfono'
  const pasos = [
    { clave: 'agendada', texto: 'Agendada', detalle: atendida ? null : confirmacion, hecho: true },
    { clave: 'consulta', texto: 'En consulta', detalle: null, hecho: atendida || Boolean(cita.enConsultaDesde) },
    { clave: 'atendida', texto: 'Atendida', detalle: null, hecho: atendida },
    {
      clave: 'cobrada',
      texto: sinCobro ? 'Sin cobro' : 'Cobrada',
      detalle: sinCobro ? 'No hay importe que cobrar' : null,
      hecho: pagada || sinCobro,
    },
  ]
  return {
    pasos,
    actual: pasos.find((paso) => !paso.hecho)?.clave ?? null,
    siguiente: siguientePaso(cita, ahora, { atendida, completa: pagada || sinCobro }),
  }
}

function siguientePaso(cita, ahora, { atendida, completa }) {
  if (atendida && completa) return { texto: 'La cita está completa: atendida y cobrada.', quien: [] }
  if (atendida) return { texto: 'Cobrar la cita en «Pago».', quien: ['recepcion'] }
  if (cita.enConsultaDesde) {
    return { texto: 'Registrar la atención con los procedimientos que se hicieron.', quien: ['especialista'] }
  }
  if (estaSinRegistrar(cita, ahora)) {
    return {
      texto: 'La hora ya pasó: registrar la atención o, si no vino, marcar la inasistencia.',
      quien: ['especialista', 'recepcion'],
    }
  }
  const esDeOtroDia = diaLocalDe(cita.fechaHoraInicio) !== diaLocalDe(new Date(ahora).toISOString())
  if (esDeOtroDia && cita.confirmacion !== 'CONFIRMADO') {
    return { texto: 'Llamar al paciente para confirmar la cita.', quien: ['recepcion'] }
  }
  return {
    texto: 'Cuando el paciente pase con el especialista, pulsar «Pasar a consulta».',
    quien: ['recepcion', 'especialista'],
  }
}

/**
 * Separa el catalogo de la atencion en sugeridos y el resto (pedido del
 * 2026-12-16: con unos 70 procedimientos se buscaban a ojo). Primero el
 * previsto al agendar, luego los del paquete del paciente y luego los que mas
 * usa el especialista; el resto sigue en el orden del catalogo.
 */
export function sugerirProcedimientos(lista, { idPrevisto = null, delPaquete = [], masUsados = [] } = {}) {
  const porId = new Map(lista.map((procedimiento) => [procedimiento.id, procedimiento]))
  const sugeridos = []
  const vistos = new Set()
  const sumar = (id, motivo) => {
    if (vistos.has(id) || !porId.has(id)) return
    vistos.add(id)
    sugeridos.push({ procedimiento: porId.get(id), motivo })
  }
  if (idPrevisto != null) sumar(idPrevisto, 'Previsto')
  delPaquete.forEach((id) => sumar(id, 'Del paquete'))
  masUsados.forEach((id) => sumar(id, 'Frecuente'))
  return { sugeridos, resto: lista.filter((procedimiento) => !vistos.has(procedimiento.id)) }
}

/**
 * Si el especialista ya tiene, a la hora de la cita, otra que ocupa su
 * franja: la misma regla con la que el backend avisa del cruce. Para decir
 * «Libre» u «Ocupado» al cambiar quien atiende (pedido del 2026-12-16).
 */
export function chocaConSuAgenda(citasDelEspecialista, cita, ahora = Date.now()) {
  const inicio = new Date(cita.fechaHoraInicio).getTime()
  const fin = new Date(cita.fechaHoraFin).getTime()
  return citasDelEspecialista.some(
    (otra) =>
      otra.id !== cita.id &&
      ocupaSuFranja(otra, ahora) &&
      new Date(otra.fechaHoraInicio).getTime() < fin &&
      new Date(otra.fechaHoraFin).getTime() > inicio
  )
}
