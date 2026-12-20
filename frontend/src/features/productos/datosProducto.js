/**
 * Datos del formulario de producto (CU-20), compartidos por el alta y la
 * edicion. El precio de venta va en soles (RB-31) y solo si se vende: los
 * insumos de un tratamiento no se cobran (ADR-104).
 */

export { formatearPrecio } from '../procedimientos/datosProcedimiento.js'

/** Para que sirve el producto (ADR-102). */
export const USOS = [
  { valor: 'INSUMO', etiqueta: 'Insumo' },
  { valor: 'VENTA', etiqueta: 'Venta' },
  { valor: 'AMBOS', etiqueta: 'Insumo y venta' },
]

export function etiquetaDeUso(valor) {
  return USOS.find((uso) => uso.valor === valor)?.etiqueta ?? valor
}

export function seVende(uso) {
  return uso === 'VENTA' || uso === 'AMBOS'
}

export const DATOS_VACIOS = {
  nombre: '',
  unidad: '',
  uso: 'INSUMO',
  precioVenta: '',
}

export const MAX_NOMBRE = 120
export const MAX_UNIDAD = 30

/** @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien */
export function validarDatosProducto(datos) {
  const errores = {}
  if (datos.nombre.trim() === '') {
    errores.nombre = 'Escribe el nombre del producto.'
  } else if (datos.nombre.trim().length > MAX_NOMBRE) {
    errores.nombre = `No puede superar los ${MAX_NOMBRE} caracteres.`
  }
  if (datos.unidad.trim() === '') {
    errores.unidad = 'Indica en qué unidad se cuenta (unidad, par, caja, frasco…).'
  } else if (datos.unidad.trim().length > MAX_UNIDAD) {
    errores.unidad = `No puede superar los ${MAX_UNIDAD} caracteres.`
  }
  if (seVende(datos.uso)) {
    if (datos.precioVenta === '') {
      errores.precioVenta = 'Un producto que se vende necesita precio de venta.'
    } else if (!(Number(datos.precioVenta) >= 0)) {
      errores.precioVenta = 'Debe ser un importe en soles, cero o mayor.'
    }
  }
  return errores
}

export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const resto = { ...errores }
  delete resto[clave]
  return resto
}

export function datosDesdeProducto(producto) {
  return {
    nombre: producto.nombre ?? '',
    unidad: producto.unidad ?? '',
    uso: producto.uso ?? 'INSUMO',
    precioVenta: producto.precioVenta == null ? '' : String(producto.precioVenta),
  }
}

export function datosParaApi(datos) {
  return {
    nombre: datos.nombre.trim(),
    unidad: datos.unidad.trim(),
    uso: datos.uso,
    precioVenta: seVende(datos.uso) && datos.precioVenta !== '' ? Number(datos.precioVenta) : null,
  }
}

/** Los minimos del formulario (texto por sede) al cuerpo de la API; lo vacio cuenta como cero. */
export function minimosParaApi(minimos) {
  return Object.entries(minimos).map(([idSede, stockMinimo]) => ({
    idSede: Number(idSede),
    stockMinimo: stockMinimo === '' ? 0 : Number(stockMinimo),
  }))
}

/** Del detalle del producto a los valores del formulario de minimos, indexados por sede. */
export function minimosDesdeExistencias(existencias) {
  return Object.fromEntries(
    existencias.map((existencia) => [String(existencia.sede.id), String(existencia.stockMinimo)])
  )
}
