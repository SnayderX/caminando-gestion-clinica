/**
 * Ayudas puras del cambio de la propia contrasena (ADR-113). El backend
 * repite cada regla: aqui solo se evita un viaje que va a fallar.
 */

export const MIN_CONTRASENA = 8

/**
 * @returns {Record<string, string>} mensaje por campo; vacio si todo esta bien
 */
export function validarCambio({ actual, nueva, repetida }) {
  const errores = {}
  if (actual === '') errores.actual = 'Escribe tu contraseña actual.'
  if (nueva.length < MIN_CONTRASENA) {
    errores.nueva = `Debe tener al menos ${MIN_CONTRASENA} caracteres.`
  } else if (nueva === actual) {
    errores.nueva = 'Tiene que ser distinta de la actual.'
  }
  if (repetida !== nueva) errores.repetida = 'No coincide con la nueva.'
  return errores
}

/** Copia de `errores` sin la clave indicada, para limpiar un aviso al corregir el campo. */
export function sinElCampo(errores, clave) {
  const copia = { ...errores }
  delete copia[clave]
  return copia
}
