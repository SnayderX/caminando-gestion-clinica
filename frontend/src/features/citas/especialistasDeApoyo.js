/**
 * Especialistas de apoyo (decision del 2026-12-14): a veces un especialista
 * de Kids atiende en America, o al reves. Recepcion lo elige con «Ver
 * especialistas de otras sedes» al agendar o reprogramar, sin asignarle la
 * sede; la agenda le abre columna solo el dia que tiene cita aqui.
 */

/** Activos que no estan entre los de la sede, en el orden en que llegan. */
export function especialistasDeApoyo(todos, deLaSede) {
  const propios = new Set(deLaSede.map((uno) => String(uno.id)))
  return (todos ?? []).filter((uno) => uno.activo && !propios.has(String(uno.id)))
}

/** «De apoyo · KI»: de que sede viene, para no confundirlo con los de aqui. */
export function origenDeApoyo(especialista) {
  const codigos = (especialista.sedes ?? []).map((sede) => sede.codigo).filter(Boolean)
  return codigos.length > 0 ? `De apoyo · ${codigos.join(', ')}` : 'De apoyo'
}
