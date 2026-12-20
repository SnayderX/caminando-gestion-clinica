/**
 * Ayudantes puros de la pantalla de Reportes (RF-19, RF-20; ADR-116).
 */
export { entregarArchivo, formatearFecha, formatearPrecio, hoyLocal, primerDiaDelMes, sumarDias } from '../caja/caja.js'
export { fechaHoraDe } from '../caja/caja.js'

import { fechaHoraDe, formatearPrecio, hoyLocal, primerDiaDelMes, sumarDias } from '../caja/caja.js'

/** Reportes disponibles, en el orden de sus pestañas. */
export const REPORTES = [
  { nombre: 'ingresos', etiqueta: 'Ingresos', icono: 'pagos' },
  { nombre: 'atenciones', etiqueta: 'Atenciones', icono: 'atenciones' },
  { nombre: 'citas', etiqueta: 'Citas', icono: 'citas' },
  { nombre: 'ventas', etiqueta: 'Ventas', icono: 'productos' },
  { nombre: 'biomecanica', etiqueta: 'Biomecánica', icono: 'fisioterapia' },
]

// --- Atajos de rango --------------------------------------------------------------

/** Lunes de la semana de `fecha` (o la propia fecha si ya es lunes); domingo cuenta como fin de semana. */
function lunesDe(fecha) {
  const diaSemana = new Date(`${fecha}T12:00:00`).getDay()
  const diasDesdeLunes = diaSemana === 0 ? 6 : diaSemana - 1
  return sumarDias(fecha, -diasDesdeLunes)
}

export function rangoHoy() {
  const hoy = hoyLocal()
  return { desde: hoy, hasta: hoy }
}

export function rangoEstaSemana() {
  const hoy = hoyLocal()
  return { desde: lunesDe(hoy), hasta: hoy }
}

export function rangoEsteMes() {
  const hoy = hoyLocal()
  return { desde: primerDiaDelMes(hoy), hasta: hoy }
}

export function rangoMesAnterior() {
  const ultimoDiaMesAnterior = sumarDias(primerDiaDelMes(hoyLocal()), -1)
  return { desde: primerDiaDelMes(ultimoDiaMesAnterior), hasta: ultimoDiaMesAnterior }
}

export const ATAJOS_RANGO = [
  { etiqueta: 'Hoy', calcular: rangoHoy },
  { etiqueta: 'Esta semana', calcular: rangoEstaSemana },
  { etiqueta: 'Este mes', calcular: rangoEsteMes },
  { etiqueta: 'Mes anterior', calcular: rangoMesAnterior },
]

// --- Formateo por TipoValor --------------------------------------------------------------

export function esNumerico(tipo) {
  return tipo === 'NUMERO' || tipo === 'MONEDA'
}

/** El valor de una celda o de un indicador, formateado segun su `TipoValor` (ADR-116). */
export function formatearValor(valor, tipo) {
  if (valor === null || valor === undefined) return '—'
  switch (tipo) {
    case 'MONEDA':
      return formatearPrecio(valor)
    case 'NUMERO':
      return typeof valor === 'number' ? valor.toLocaleString('es-PE') : String(valor)
    case 'FECHA':
      return fechaHoraDe(valor)
    default:
      return String(valor)
  }
}

// --- Escala del grafico de barras --------------------------------------------------------------

export const GRAFICO = { alto: 160, margenY: 16, anchoBarra: 18, espacioBarra: 10 }

/** Coordenadas de cada barra de la serie, escaladas al valor mas alto (0 si la serie esta vacia o es toda cero). */
export function barrasDeSerie(serie, dimensiones = GRAFICO) {
  const { alto, margenY, anchoBarra, espacioBarra } = dimensiones
  const altoUtil = alto - margenY * 2
  const maximo = Math.max(0, ...serie.map((punto) => Number(punto.valor) || 0))
  return serie.map((punto, indice) => {
    const valor = Number(punto.valor) || 0
    const alturaBarra = maximo === 0 ? 0 : (altoUtil * valor) / maximo
    return {
      fecha: punto.fecha,
      valor,
      x: indice * (anchoBarra + espacioBarra),
      y: margenY + (altoUtil - alturaBarra),
      ancho: anchoBarra,
      alto: alturaBarra,
    }
  })
}

/** Ancho del lienzo del grafico para que quepan todos los puntos, uno al lado del otro. */
export function anchoGrafico(cantidadPuntos, dimensiones = GRAFICO) {
  const { anchoBarra, espacioBarra } = dimensiones
  return Math.max(1, cantidadPuntos) * (anchoBarra + espacioBarra)
}
