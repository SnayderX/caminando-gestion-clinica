/**
 * Ayudas puras de recetas (Fase 2, ADR-101; RF-16): el formulario de lineas
 * y su conversion al cuerpo de la API. Sin React ni fetch.
 */

export const LINEA_VACIA = {
  medicamento: '',
  dosis: '',
  frecuencia: '',
  duracion: '',
  // Producto de venta del catalogo (decision del 2026-12-10): vacio es texto libre.
  idProducto: '',
  cantidad: '1',
}

export const RECETA_VACIA = {
  lineas: [LINEA_VACIA],
  indicaciones: '',
  recomendaciones: '',
}

const textoONulo = (valor) => (valor.trim() === '' ? null : valor.trim())

/** Las lineas que de verdad llevan medicamento; las filas vacias se ignoran. */
const conProducto = (linea) => (linea.idProducto ?? '') !== ''

export function lineasCompletas(lineas) {
  return lineas.filter((linea) => conProducto(linea) || linea.medicamento.trim() !== '')
}

/**
 * Comprueba el formulario antes de enviarlo.
 *
 * @returns {string|null} motivo del rechazo, o nulo si se puede emitir
 */
export function motivoDeRechazo(datos) {
  const completas = lineasCompletas(datos.lineas)
  if (completas.length === 0) {
    return 'Indica al menos un medicamento.'
  }
  const cantidadInvalida = completas.some(
    (linea) =>
      conProducto(linea) &&
      !(Number.isInteger(Number(linea.cantidad)) && Number(linea.cantidad) > 0)
  )
  if (cantidadInvalida) return 'La cantidad de cada producto debe ser un número entero mayor que cero.'
  return null
}

/**
 * @param {Array} productos catalogo de venta, para poner el nombre del
 *     producto como medicamento (el backend lo vuelve a fijar)
 */
export function recetaParaApi(datos, productos = []) {
  return {
    lineas: lineasCompletas(datos.lineas).map((linea) => {
      const producto = conProducto(linea)
        ? productos.find((uno) => String(uno.id) === String(linea.idProducto))
        : null
      return {
        medicamento: producto ? producto.nombre : linea.medicamento.trim(),
        dosis: textoONulo(linea.dosis),
        frecuencia: textoONulo(linea.frecuencia),
        duracion: textoONulo(linea.duracion),
        idProducto: conProducto(linea) ? Number(linea.idProducto) : null,
        cantidad: conProducto(linea) ? Number(linea.cantidad) : null,
      }
    }),
    indicaciones: textoONulo(datos.indicaciones),
    recomendaciones: textoONulo(datos.recomendaciones),
  }
}

/** Una linea de la receta emitida en una sola frase, para el listado. */
export function describirLinea(linea) {
  return [
    linea.medicamento,
    linea.cantidad != null ? `cantidad: ${linea.cantidad}` : null,
    linea.dosis,
    linea.frecuencia,
    linea.duracion,
  ]
    .filter(Boolean)
    .join(' · ')
}

/** Las lineas con producto de venta, como lineas de una venta (decision del 2026-12-10). */
export function productosDeLaReceta(receta) {
  return receta.lineas
    .filter((linea) => linea.idProducto != null)
    .map((linea) => ({ idProducto: String(linea.idProducto), cantidad: String(linea.cantidad ?? 1) }))
}

/** Devuelve las lineas con la de la posicion indicada cambiada, sin mutar. */
export function cambiarLinea(lineas, indice, clave, valor) {
  return lineas.map((linea, actual) =>
    actual === indice ? { ...linea, [clave]: valor } : linea
  )
}

/** Quita una linea; siempre queda al menos una fila para escribir. */
export function quitarLinea(lineas, indice) {
  const restantes = lineas.filter((linea, actual) => actual !== indice)
  return restantes.length === 0 ? [LINEA_VACIA] : restantes
}
