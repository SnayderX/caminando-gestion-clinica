/**
 * «Buenos días» desde las 5 hasta las 12, «Buenas tardes» hasta las 19 y
 * despues «Buenas noches», que sigue de madrugada.
 */
export function saludoPara(hora) {
  if (hora < 5) return 'Buenas noches'
  if (hora < 12) return 'Buenos días'
  if (hora < 19) return 'Buenas tardes'
  return 'Buenas noches'
}
