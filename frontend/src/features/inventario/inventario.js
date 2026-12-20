/**
 * Ayudas puras del inventario (Fase 2, ADR-102; RF-26): etiquetas de los
 * movimientos, formularios de movimiento y traslado, y los insumos que
 * comparten el procedimiento y la atencion (RB-28). Sin React ni fetch.
 */

const TIPOS_MOVIMIENTO = {
  ENTRADA: { etiqueta: 'Entrada', clase: 'etiqueta--exito' },
  SALIDA: { etiqueta: 'Salida', clase: 'etiqueta--aviso' },
  AJUSTE: { etiqueta: 'Ajuste', clase: '' },
  TRASLADO_SALIDA: { etiqueta: 'Traslado (salida)', clase: 'etiqueta--aviso' },
  TRASLADO_ENTRADA: { etiqueta: 'Traslado (entrada)', clase: 'etiqueta--exito' },
  CONSUMO_ATENCION: { etiqueta: 'Consumo por atención', clase: 'etiqueta--primaria' },
  VENTA: { etiqueta: 'Venta', clase: 'etiqueta--primaria' },
  ANULACION_VENTA: { etiqueta: 'Anulación de venta', clase: 'etiqueta--exito' },
}

/** Los que una persona registra en pantalla; el resto los produce el sistema. */
/** Todos los tipos que pueden aparecer en el historial, para filtrarlo. */
export const TIPOS_HISTORIAL = Object.keys(TIPOS_MOVIMIENTO)

export const TIPOS_MANUALES = [
  { valor: 'ENTRADA', etiqueta: 'Entrada' },
  { valor: 'SALIDA', etiqueta: 'Salida' },
  { valor: 'AJUSTE', etiqueta: 'Ajuste (cantidad contada)' },
]

export function etiquetaDeTipoMovimiento(tipo) {
  return TIPOS_MOVIMIENTO[tipo]?.etiqueta ?? tipo ?? '—'
}

export function claseDeTipoMovimiento(tipo) {
  return TIPOS_MOVIMIENTO[tipo]?.clase ?? ''
}

/** Cantidad con signo explicito, para el historial: +10, -3. */
export function formatearCantidadConSigno(cantidad) {
  return cantidad > 0 ? `+${cantidad}` : String(cantidad)
}

export const MOVIMIENTO_VACIO = {
  tipo: 'ENTRADA',
  idProducto: '',
  cantidad: '',
  motivo: '',
}

export const TRASLADO_VACIO = {
  idProducto: '',
  idSedeDestino: '',
  cantidad: '',
  motivo: '',
}

const esEntero = (valor) => valor !== '' && Number.isInteger(Number(valor))

/** @returns {Record<string, string>} mensaje por campo invalido; vacio si todo va bien */
export function validarMovimiento(datos) {
  const errores = {}
  if (datos.idProducto === '') errores.idProducto = 'Elige el producto.'
  if (!esEntero(datos.cantidad)) {
    errores.cantidad = 'Escribe una cantidad entera.'
  } else if (datos.tipo === 'AJUSTE' ? Number(datos.cantidad) < 0 : Number(datos.cantidad) <= 0) {
    errores.cantidad =
      datos.tipo === 'AJUSTE' ? 'La cantidad contada no puede ser negativa.' : 'Debe ser mayor que cero.'
  }
  if (datos.motivo.trim() === '') errores.motivo = 'Indica el motivo.'
  return errores
}

export function validarTraslado(datos, idSedeOrigen) {
  const errores = {}
  if (datos.idProducto === '') errores.idProducto = 'Elige el producto.'
  if (datos.idSedeDestino === '') {
    errores.idSedeDestino = 'Elige la sede de destino.'
  } else if (String(datos.idSedeDestino) === String(idSedeOrigen)) {
    errores.idSedeDestino = 'La sede de destino debe ser distinta de la de origen.'
  }
  if (!esEntero(datos.cantidad) || Number(datos.cantidad) <= 0) {
    errores.cantidad = 'Escribe una cantidad entera mayor que cero.'
  }
  if (datos.motivo.trim() === '') errores.motivo = 'Indica el motivo.'
  return errores
}

export function movimientoParaApi(datos, idSede) {
  return {
    tipo: datos.tipo,
    idSede: Number(idSede),
    idProducto: Number(datos.idProducto),
    cantidad: Number(datos.cantidad),
    motivo: datos.motivo.trim(),
  }
}

export function trasladoParaApi(datos, idSedeOrigen) {
  return {
    idProducto: Number(datos.idProducto),
    idSedeOrigen: Number(idSedeOrigen),
    idSedeDestino: Number(datos.idSedeDestino),
    cantidad: Number(datos.cantidad),
    motivo: datos.motivo.trim(),
  }
}

export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const resto = { ...errores }
  delete resto[clave]
  return resto
}

// --- Insumos (RB-28), compartidos por procedimiento y atencion ---------------

export const INSUMO_VACIO = { idProducto: '', cantidad: '' }

/** Del detalle de la API (`[{producto, cantidad}]`) al formulario. */
export function insumosDesdeApi(insumos) {
  return (insumos ?? []).map((insumo) => ({
    idProducto: String(insumo.producto.id),
    cantidad: String(insumo.cantidad),
  }))
}

/** Al cuerpo de la API, sin las filas sin producto. */
export function insumosParaApi(insumos) {
  return insumos
    .filter((insumo) => insumo.idProducto !== '')
    .map((insumo) => ({ idProducto: Number(insumo.idProducto), cantidad: Number(insumo.cantidad) }))
}

/** @returns {string|null} motivo del rechazo de las filas de insumos, o nulo */
export function motivoDeRechazoInsumos(insumos) {
  const conProducto = insumos.filter((insumo) => insumo.idProducto !== '')
  const invalida = conProducto.find((insumo) => !esEntero(insumo.cantidad) || Number(insumo.cantidad) <= 0)
  if (invalida) return 'Cada insumo necesita una cantidad entera mayor que cero.'
  const ids = conProducto.map((insumo) => insumo.idProducto)
  if (new Set(ids).size !== ids.length) return 'Hay un producto repetido en los insumos.'
  return null
}

export function cambiarInsumo(insumos, indice, clave, valor) {
  return insumos.map((insumo, actual) => (actual === indice ? { ...insumo, [clave]: valor } : insumo))
}

export function quitarInsumo(insumos, indice) {
  return insumos.filter((insumo, actual) => actual !== indice)
}

/**
 * Propuesta de consumo para la atencion: la suma de los insumos de los
 * procedimientos elegidos (RB-28), en el orden en que aparecen. El
 * especialista la ajusta despues.
 */
export function sumarInsumosDe(procedimientos) {
  const sumados = new Map()
  for (const procedimiento of procedimientos) {
    for (const insumo of procedimiento.insumos ?? []) {
      const clave = String(insumo.producto.id)
      sumados.set(clave, (sumados.get(clave) ?? 0) + insumo.cantidad)
    }
  }
  return [...sumados].map(([idProducto, cantidad]) => ({ idProducto, cantidad: String(cantidad) }))
}

/** Texto de un insumo consumido: "2 par · Guantes". Sin precio: los insumos no se cobran (ADR-104). */
export function describirInsumo(insumo) {
  return `${insumo.cantidad} ${insumo.producto.unidad} · ${insumo.producto.nombre}`
}
