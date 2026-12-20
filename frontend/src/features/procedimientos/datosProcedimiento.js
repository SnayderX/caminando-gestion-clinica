/**
 * Datos del formulario de procedimiento (CU-17), compartidos por el alta y
 * la edicion. La duracion y el precio son opcionales; el precio va en soles
 * (RB-31).
 */

import {
  insumosDesdeApi,
  insumosParaApi,
  motivoDeRechazoInsumos,
} from '../inventario/inventario.js'

export const DATOS_VACIOS = {
  nombre: '',
  // Al menos una (reunion del 2026-09-04, cambia RB-27): ids como numeros.
  idsEspecialidades: [],
  duracionSugeridaMinutos: '',
  precioReferencia: '',
  // Insumos que consume (RB-28): filas de producto y cantidad.
  insumos: [],
}

export const MAX_NOMBRE = 120

/** @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien */
export function validarDatosProcedimiento(datos) {
  const errores = {}
  if (datos.nombre.trim() === '') {
    errores.nombre = 'Escribe el nombre del procedimiento.'
  } else if (datos.nombre.trim().length > MAX_NOMBRE) {
    errores.nombre = `No puede superar los ${MAX_NOMBRE} caracteres.`
  }
  if (datos.idsEspecialidades.length === 0) {
    errores.idsEspecialidades = 'Elige al menos una especialidad.'
  }
  if (datos.duracionSugeridaMinutos !== '' && !(Number(datos.duracionSugeridaMinutos) > 0)) {
    errores.duracionSugeridaMinutos = 'Debe ser un número de minutos mayor que cero.'
  }
  if (datos.precioReferencia !== '' && !(Number(datos.precioReferencia) >= 0)) {
    errores.precioReferencia = 'Debe ser un importe en soles, cero o mayor.'
  }
  const problemaInsumos = motivoDeRechazoInsumos(datos.insumos ?? [])
  if (problemaInsumos) {
    errores.insumos = problemaInsumos
  }
  return errores
}

export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const resto = { ...errores }
  delete resto[clave]
  return resto
}

export function datosDesdeProcedimiento(procedimiento) {
  return {
    nombre: procedimiento.nombre ?? '',
    idsEspecialidades: (procedimiento.especialidades ?? []).map((especialidad) => especialidad.id),
    duracionSugeridaMinutos:
      procedimiento.duracionSugeridaMinutos == null ? '' : String(procedimiento.duracionSugeridaMinutos),
    precioReferencia:
      procedimiento.precioReferencia == null ? '' : String(procedimiento.precioReferencia),
    insumos: insumosDesdeApi(procedimiento.insumos),
  }
}

export function datosParaApi(datos) {
  return {
    nombre: datos.nombre.trim(),
    idsEspecialidades: datos.idsEspecialidades.map(Number),
    duracionSugeridaMinutos:
      datos.duracionSugeridaMinutos === '' ? null : Number(datos.duracionSugeridaMinutos),
    precioReferencia: datos.precioReferencia === '' ? null : Number(datos.precioReferencia),
    insumos: insumosParaApi(datos.insumos ?? []),
  }
}

/** Precio en soles para mostrar; guion si no esta definido. */
export function formatearPrecio(valor) {
  if (valor == null) return '—'
  return `S/ ${Number(valor).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}
