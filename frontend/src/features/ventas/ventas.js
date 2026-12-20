/**
 * Ayudas puras de las ventas (Fase 2, modulo 6; RF-27, RB-26, RB-31):
 * metodos de pago, estados, formulario de nueva venta y su total. Sin React
 * ni fetch.
 */

export { formatearPrecio } from '../procedimientos/datosProcedimiento.js'

/** Metodos de pago aprobados (RB-26); todos se registran, ninguno se procesa. */
export const METODOS_PAGO = [
  { valor: 'EFECTIVO', etiqueta: 'Efectivo', icono: 'efectivo' },
  { valor: 'YAPE', etiqueta: 'Yape', icono: 'movil' },
  { valor: 'PLIN', etiqueta: 'Plin', icono: 'movil' },
  { valor: 'TRANSFERENCIA', etiqueta: 'Transferencia', icono: 'transferencia' },
  { valor: 'TARJETA_CREDITO', etiqueta: 'Tarjeta de crédito', icono: 'tarjeta' },
  { valor: 'TARJETA_DEBITO', etiqueta: 'Tarjeta de débito', icono: 'tarjeta' },
]

/** Icono generico del metodo (sin logos de marcas): billete, movil, flechas o tarjeta. */
export function iconoDeMetodoPago(valor) {
  return METODOS_PAGO.find((metodo) => metodo.valor === valor)?.icono ?? 'pagos'
}

const ESTADOS = {
  REGISTRADO: { etiqueta: 'Registrada', clase: 'etiqueta--exito' },
  ANULADO: { etiqueta: 'Anulada', clase: 'etiqueta--error' },
}

export function etiquetaDeMetodoPago(valor) {
  return METODOS_PAGO.find((metodo) => metodo.valor === valor)?.etiqueta ?? valor ?? '—'
}

export function etiquetaDeEstado(estado) {
  return ESTADOS[estado]?.etiqueta ?? estado ?? '—'
}

export function claseDeEstado(estado) {
  return ESTADOS[estado]?.clase ?? ''
}

export const LINEA_VACIA = { idProducto: '', cantidad: '1' }

export const VENTA_VACIA = {
  paciente: null,
  lineas: [LINEA_VACIA],
  metodoPago: 'EFECTIVO',
}

const esEntero = (valor) => valor !== '' && Number.isInteger(Number(valor))

/** Solo se vende lo activo, de venta y con precio (ADR-104). */
export function productosVendibles(productos) {
  return (productos ?? []).filter(
    (producto) => producto.activo && producto.uso !== 'INSUMO' && producto.precioVenta != null
  )
}

function productoDe(productos, idProducto) {
  return productos.find((producto) => String(producto.id) === String(idProducto)) ?? null
}

/** Importe de una linea con el precio de catalogo actual; cero si falta algo. */
export function importeDeLinea(linea, productos) {
  const producto = productoDe(productos, linea.idProducto)
  if (!producto || producto.precioVenta == null || !esEntero(linea.cantidad)) return 0
  return producto.precioVenta * Number(linea.cantidad)
}

/** Total previsto de la venta; el backend lo recalcula con el precio vigente al registrarla. */
export function totalDe(lineas, productos) {
  return lineas.reduce((suma, linea) => suma + importeDeLinea(linea, productos), 0)
}

/** @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien */
export function validarVenta(datos) {
  const errores = {}
  const conProducto = datos.lineas.filter((linea) => linea.idProducto !== '')
  if (conProducto.length === 0) {
    errores.lineas = 'Añade al menos un producto.'
  } else if (conProducto.some((linea) => !esEntero(linea.cantidad) || Number(linea.cantidad) <= 0)) {
    errores.lineas = 'Cada producto necesita una cantidad entera mayor que cero.'
  } else {
    const ids = conProducto.map((linea) => linea.idProducto)
    if (new Set(ids).size !== ids.length) errores.lineas = 'Hay un producto repetido.'
  }
  if (!datos.metodoPago) errores.metodoPago = 'Elige el método de pago.'
  return errores
}

export function ventaParaApi(datos, idSede) {
  return {
    idSede: Number(idSede),
    idPaciente: datos.paciente ? datos.paciente.id : null,
    lineas: datos.lineas
      .filter((linea) => linea.idProducto !== '')
      .map((linea) => ({ idProducto: Number(linea.idProducto), cantidad: Number(linea.cantidad) })),
    metodoPago: datos.metodoPago,
  }
}

export function cambiarLinea(lineas, indice, clave, valor) {
  return lineas.map((linea, actual) => (actual === indice ? { ...linea, [clave]: valor } : linea))
}

export function quitarLinea(lineas, indice) {
  const restantes = lineas.filter((linea, actual) => actual !== indice)
  return restantes.length === 0 ? [LINEA_VACIA] : restantes
}

export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const resto = { ...errores }
  delete resto[clave]
  return resto
}

/** Quien compro: el paciente con ficha o, sin ella, "Sin ficha". */
export function nombreDelComprador(paciente) {
  if (!paciente) return 'Sin ficha'
  return [paciente.nombres, paciente.apellidos].filter(Boolean).join(' ') || paciente.codigo
}
