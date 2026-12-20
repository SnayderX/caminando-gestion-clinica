/**
 * Iniciales para el avatar de la navegacion, a partir del nombre de la
 * persona (ADR-089). El backend ya cae al identificador de acceso cuando la
 * cuenta no tiene nombre, asi que aqui siempre llega algo. Lo comparten la
 * barra superior y el cajon lateral.
 */
export function iniciales(nombre) {
  const partes = (nombre ?? '?').trim().split(/\s+/)
  return partes
    .slice(0, 2)
    .map((parte) => parte[0])
    .join('')
    .toUpperCase()
}
