/**
 * Ayudantes puros de paquetes en cuotas (ADR-125): fechas propuestas,
 * etiquetas de estado y validacion del formulario del catalogo.
 */

export const ESTADOS_CUOTA = {
  PAGADA: { etiqueta: 'Pagada', clase: 'etiqueta--exito' },
  VENCIDA: { etiqueta: 'Vencida', clase: 'etiqueta--error' },
  POR_VENCER: { etiqueta: 'Por vencer', clase: 'etiqueta--aviso' },
  PENDIENTE: { etiqueta: 'Pendiente', clase: '' },
}

export const ESTADOS_PAQUETE = {
  ACTIVO: { etiqueta: 'Activo', clase: 'etiqueta--primaria' },
  COMPLETADO: { etiqueta: 'Completado', clase: 'etiqueta--exito' },
  ABANDONADO: { etiqueta: 'Abandonado', clase: 'etiqueta--error' },
}

/**
 * Un vencimiento por cuota, mensual desde `desde` (`YYYY-MM-DD`): la primera
 * ese dia y las siguientes el mismo dia de cada mes, o el ultimo del mes si
 * no existe (31 de enero, 28 de febrero). Se pueden cambiar una a una.
 */
export function vencimientosPropuestos(desde, cuotas) {
  const [anio, mes, dia] = desde.split('-').map(Number)
  const fechas = []
  for (let i = 0; i < cuotas; i++) {
    const ultimoDia = new Date(Date.UTC(anio, mes - 1 + i + 1, 0)).getUTCDate()
    const fecha = new Date(Date.UTC(anio, mes - 1 + i, Math.min(dia, ultimoDia)))
    fechas.push(fecha.toISOString().slice(0, 10))
  }
  return fechas
}

/** Importes de las cuotas como los calcula el backend: iguales y el resto en la ultima. */
export function importesDeCuotas(precio, cuotas) {
  const centimos = Math.round(Number(precio) * 100)
  const cuota = Math.floor(centimos / cuotas)
  return Array.from({ length: cuotas }, (_, i) =>
    (i === cuotas - 1 ? centimos - cuota * (cuotas - 1) : cuota) / 100
  )
}

/** Un procedimiento del paquete con sus sesiones (varios desde el 2026-12-10). */
export const INCLUIDO_VACIO = { idProcedimiento: '', sesiones: '' }

export const DATOS_VACIOS = {
  nombre: '',
  procedimientos: [INCLUIDO_VACIO],
  precio: '',
  numeroCuotas: '1',
  activo: true,
}

export function datosDesdePaquete(paquete) {
  return {
    nombre: paquete.nombre,
    procedimientos: paquete.procedimientos.map((uno) => ({
      idProcedimiento: String(uno.procedimiento.id),
      sesiones: String(uno.sesiones),
    })),
    precio: String(paquete.precio),
    numeroCuotas: String(paquete.numeroCuotas),
    activo: paquete.activo,
  }
}

/** Errores por campo; vacio si se puede enviar. */
export function validarDatosPaquete(datos) {
  const errores = {}
  if (!datos.nombre.trim()) errores.nombre = 'Indica el nombre.'
  const incluidos = datos.procedimientos
  const ids = incluidos.map((uno) => uno.idProcedimiento).filter(Boolean)
  if (incluidos.some((uno) => !uno.idProcedimiento)) {
    errores.procedimientos = 'Elige el procedimiento de cada línea.'
  } else if (new Set(ids).size !== ids.length) {
    errores.procedimientos = 'Un procedimiento va una sola vez: suma sus sesiones en esa línea.'
  } else if (
    incluidos.some((uno) => {
      const sesiones = Number(uno.sesiones)
      return uno.sesiones === '' || !Number.isInteger(sesiones) || sesiones < 1 || sesiones > 100
    })
  ) {
    errores.procedimientos = 'Cada procedimiento lleva entre 1 y 100 sesiones.'
  }
  const precio = Number(datos.precio)
  if (datos.precio === '' || !Number.isFinite(precio) || precio <= 0) {
    errores.precio = 'Indica un precio mayor que cero.'
  }
  const cuotas = Number(datos.numeroCuotas)
  if (!Number.isInteger(cuotas) || cuotas < 1 || cuotas > 36) {
    errores.numeroCuotas = 'Entre 1 y 36 cuotas.'
  }
  return errores
}

export function datosParaApi(datos) {
  return {
    nombre: datos.nombre.trim(),
    procedimientos: datos.procedimientos.map((uno) => ({
      idProcedimiento: Number(uno.idProcedimiento),
      sesiones: Number(uno.sesiones),
    })),
    precio: Number(datos.precio),
    numeroCuotas: Number(datos.numeroCuotas),
    activo: datos.activo,
  }
}

/** «4 de Láser + 2 de Curación». */
export function describirProcedimientos(paquete) {
  return paquete.procedimientos
    .map((uno) => `${uno.sesiones} de ${uno.procedimiento.nombre}`)
    .join(' + ')
}

/** Fecha `YYYY-MM-DD` legible: «13 oct 2026». */
export function fechaCorta(fecha) {
  if (!fecha) return ''
  return new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  })
}
