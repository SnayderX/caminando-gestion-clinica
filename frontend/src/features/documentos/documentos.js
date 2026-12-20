/**
 * Reglas de presentacion de los documentos clinicos.
 *
 * Los limites repiten los que valida el backend, que es la autoridad: aqui solo
 * se adelantan para no hacer subir un archivo que se va a rechazar.
 */

/** Categorias clinicas aprobadas (ADR-034). */
export const TIPOS = [
  { valor: 'EXAMEN', etiqueta: 'Examen' },
  { valor: 'FOTOGRAFIA', etiqueta: 'Fotografía' },
  { valor: 'HISTORIA_ANTERIOR', etiqueta: 'Historia anterior' },
  // La genera el sistema desde la atencion (ADR-101): se ve, no se sube ni se elimina (RB-33).
  { valor: 'RECETA', etiqueta: 'Receta', generado: true },
]

/** Las categorias que una persona puede subir a mano. */
export const TIPOS_SUBIBLES = TIPOS.filter((tipo) => !tipo.generado)

/** Un documento generado por el sistema no se elimina (RB-33). */
export function esEliminable(documento) {
  return !TIPOS.find((tipo) => tipo.valor === documento.tipo)?.generado
}

export const MAX_BYTES = 10 * 1024 * 1024

export const FORMATOS_ADMITIDOS = [
  'application/pdf',
  'image/jpeg',
  'image/png',
  'image/webp',
]

/** Valor del atributo `accept` del campo de archivo. */
export const ACEPTA = FORMATOS_ADMITIDOS.join(',')

export function etiquetaDeTipo(valor) {
  return TIPOS.find((tipo) => tipo.valor === valor)?.etiqueta ?? valor
}

/**
 * Comprueba el archivo antes de enviarlo.
 *
 * @returns {string|null} motivo del rechazo, o nulo si es admisible
 */
export function motivoDeRechazo(archivo) {
  if (!archivo) return 'Elige un archivo.'
  if (archivo.size === 0) return 'El archivo está vacío.'
  if (archivo.size > MAX_BYTES) {
    return `El archivo supera los ${MAX_BYTES / (1024 * 1024)} MB.`
  }
  if (!FORMATOS_ADMITIDOS.includes(archivo.type)) {
    return 'Solo se admiten archivos PDF, JPG, PNG y WebP.'
  }
  return null
}

/** Tamano legible, para el listado. */
export function formatearTamano(bytes) {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

/** Fecha legible en formato local, para el listado. */
export function formatearFecha(instante) {
  if (!instante) return '—'
  return new Date(instante).toLocaleString('es-PE', {
    dateStyle: 'medium',
    timeStyle: 'short',
  })
}
