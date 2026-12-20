/** Cuantos tonos tiene la paleta de avatares (`--avatar-N-*` en index.css). */
export const TONOS_AVATAR = 8

/**
 * Clase del tono de avatar de una persona o sede. Sale de su nombre, asi
 * que la misma persona tiene siempre el mismo color en todas las pantallas
 * y se reconoce de un vistazo. El color acompaña: las iniciales siguen ahi.
 */
export function tonoAvatar(texto) {
  const base = String(texto ?? '')
    .trim()
    .toLowerCase()
  let suma = 0
  for (const caracter of base)
    suma = (suma * 31 + caracter.codePointAt(0)) % 9973
  return `avatar--tono-${(suma % TONOS_AVATAR) + 1}`
}
