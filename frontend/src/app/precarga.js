import {
  PaginaAgenda,
  PaginaDetalleCita,
  PaginaDetallePaciente,
  PaginaInicio,
  PaginaPacientes,
} from './pantallas.js'

/**
 * Cada pantalla se descarga al abrirla (pantallas.js), lo que aligera la primera
 * visita pero hacia esperar al entrar: medido en un celular con 4G lenta, del
 * login al Inicio pasaba de 0,3 s a 1,2 s. Las pantallas que abre cualquier
 * rol se bajan en segundo plano en cuanto la pagina queda quieta, mientras la
 * persona escribe su usuario.
 */
const FRECUENTES = [
  PaginaInicio,
  PaginaAgenda,
  PaginaDetalleCita,
  PaginaPacientes,
  PaginaDetallePaciente,
]

const enReposo = (tarea) =>
  'requestIdleCallback' in window
    ? window.requestIdleCallback(tarea, { timeout: 3000 })
    : window.setTimeout(tarea, 1000)

export function precargarPantallasFrecuentes() {
  const empezar = () =>
    enReposo(() => {
      // Una precarga fallida no importa: la pantalla se pedira al abrirla.
      FRECUENTES.forEach((pantalla) => pantalla.precargar().catch(() => {}))
    })
  if (document.readyState === 'complete') empezar()
  else window.addEventListener('load', empezar, { once: true })
}
