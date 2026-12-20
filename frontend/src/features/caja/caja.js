/**
 * Ayudantes puros de la pantalla de Caja (RF-18, ADR-115).
 */
export { formatearPrecio } from '../procedimientos/datosProcedimiento.js'
export { hoyLocal, sumarDias } from '../citas/citas.js'

/** Primer dia del mes de una fecha `YYYY-MM-DD`. */
export function primerDiaDelMes(fecha) {
  return `${fecha.slice(0, 7)}-01`
}

/** Texto y tono de la diferencia del arqueo: cuadra, faltan o sobran soles. */
export function describirDiferencia(diferencia) {
  const valor = Number(diferencia)
  if (!Number.isFinite(valor) || Math.abs(valor) < 0.005) {
    return { texto: 'Cuadra', clase: 'etiqueta--exito' }
  }
  const monto = Math.abs(valor).toLocaleString('es-PE', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
  return valor < 0
    ? { texto: `Faltan S/ ${monto}`, clase: 'etiqueta--error' }
    : { texto: `Sobran S/ ${monto}`, clase: 'etiqueta--aviso' }
}

/** Lo contado menos lo esperado, con lo que se escribe en el campo tal cual. */
export function diferenciaDe(contado, esperado) {
  const valor = Number(String(contado).replace(',', '.'))
  if (contado === '' || !Number.isFinite(valor)) return null
  return Math.round((valor - Number(esperado)) * 100) / 100
}

export function validarCierre(contado) {
  const valor = Number(String(contado).replace(',', '.'))
  if (contado === '' || !Number.isFinite(valor)) {
    return 'Indica cuánto efectivo hay en caja.'
  }
  if (valor < 0) return 'El efectivo contado no puede ser negativo.'
  return null
}

/** Fecha `YYYY-MM-DD` legible: «sáb 13 sep 2026». */
export function formatearFecha(fecha) {
  if (!fecha) return ''
  return new Date(`${fecha}T12:00:00`).toLocaleDateString('es-PE', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  })
}

/** Instante ISO como hora local corta: «14:05». */
export function horaDe(instante) {
  if (!instante) return ''
  return new Date(instante).toLocaleTimeString('es-PE', {
    hour: '2-digit',
    minute: '2-digit',
  })
}

/** Instante ISO como fecha y hora: «13/09/2026 14:05». */
export function fechaHoraDe(instante) {
  if (!instante) return ''
  return new Date(instante).toLocaleString('es-PE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

/** Entrega un archivo al navegador: pestaña nueva para el PDF, descarga para el resto. */
export function entregarArchivo(contenido, nombre, abrir) {
  const url = URL.createObjectURL(contenido)
  if (abrir) {
    window.open(url, '_blank', 'noopener')
  } else {
    const enlace = document.createElement('a')
    enlace.href = url
    enlace.download = nombre
    enlace.click()
  }
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}
