/**
 * Presentacion del historial del sistema anterior (ADR-129). El estado ya
 * viene traducido del backend; aqui solo se le pone texto y tono, siempre los
 * dos juntos (Sistema Visual: el color de estado nunca va solo).
 */

export const ESTADOS_ANTERIORES = {
  ATENDIDA: { etiqueta: 'Atendida', clase: 'etiqueta--exito' },
  NO_ASISTIO: { etiqueta: 'No asistió', clase: 'etiqueta--error' },
  CANCELADA: { etiqueta: 'Cancelada', clase: '' },
  REPROGRAMADA: { etiqueta: 'Reprogramada', clase: 'etiqueta--aviso' },
}

export function estadoAnterior(valor) {
  return ESTADOS_ANTERIORES[valor] ?? { etiqueta: valor, clase: '' }
}

/** «10/03/2024» a partir de «2024-03-10»; a mediodia para que la zona horaria no cambie el dia. */
export function fechaAnterior(fecha) {
  return new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  })
}

/** «10:30» a partir de «10:30:00»; nulo si la atencion no tenia cita. */
export function horaAnterior(hora) {
  return hora ? hora.slice(0, 5) : null
}

/**
 * Cifras de la cabecera: cuantas visitas hay, cuantas se atendieron y entre
 * que fechas. Las visitas llegan de la mas reciente a la mas antigua.
 */
export function resumenAnterior(visitas) {
  if (visitas.length === 0) return null
  return {
    total: visitas.length,
    atendidas: visitas.filter((visita) => visita.estado === 'ATENDIDA').length,
    primera: visitas.at(-1).fecha,
    ultima: visitas[0].fecha,
  }
}

/** Agrupa por año, conservando el orden en que llegan. */
export function porAnio(visitas) {
  const grupos = []
  for (const visita of visitas) {
    const anio = visita.fecha.slice(0, 4)
    const actual = grupos.at(-1)
    if (actual?.anio === anio) actual.visitas.push(visita)
    else grupos.push({ anio, visitas: [visita] })
  }
  return grupos
}
