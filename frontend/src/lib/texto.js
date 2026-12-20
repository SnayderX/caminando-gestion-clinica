/**
 * Ayudas de texto compartidas por las pantallas: busqueda tolerante a tildes
 * y mayusculas, y el plural castellano simple de una unidad.
 */

/** Minusculas y sin tildes, para comparar lo que escribe una persona con lo que hay. */
export function normalizar(texto) {
  return (texto ?? '')
    .toString()
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .trim()
}

/**
 * Si `busqueda` aparece en alguno de los `campos` (cadenas o arreglos de
 * cadenas), sin distinguir tildes ni mayusculas. Una busqueda vacia coincide
 * con todo, asi el filtro "sin escribir nada" no oculta filas.
 */
export function coincide(busqueda, ...campos) {
  const aguja = normalizar(busqueda)
  if (!aguja) return true
  return campos
    .flat()
    .filter((campo) => campo != null)
    .some((campo) => normalizar(campo).includes(aguja))
}

/**
 * Orden alfabetico por nombre con los inactivos al final: lo vigente primero,
 * lo que ya no se usa despues, y dentro de cada grupo por nombre.
 */
export function ordenarPorNombreYActivo(elementos, nombreDe) {
  return [...elementos].sort((a, b) => {
    if (Boolean(a.activo) !== Boolean(b.activo)) return a.activo ? -1 : 1
    return normalizar(nombreDe(a)).localeCompare(normalizar(nombreDe(b)), 'es')
  })
}

/** "7 unidades", "1 par", "3 frascos": plural castellano simple para la unidad de un producto. */
export function pluralDe(unidad, cantidad) {
  if (!unidad || Math.abs(cantidad) === 1 || unidad.endsWith('s')) return unidad
  return /[aeiouáéíóú]$/i.test(unidad) ? `${unidad}s` : `${unidad}es`
}

/**
 * El celular para leerlo (pedido de la clinica del 2026-12-14): el peruano en
 * grupos de tres, «999 999 999». Uno extranjero («+54…») queda como se
 * guardo, porque el largo del codigo de pais cambia. Solo para mostrar: se
 * copia y se busca sin espacios.
 */
export function formatearCelular(celular) {
  if (celular == null) return celular
  const texto = String(celular)
  return /^9\d{8}$/.test(texto) ? texto.replace(/^(\d{3})(\d{3})(\d{3})$/, '$1 $2 $3') : texto
}
