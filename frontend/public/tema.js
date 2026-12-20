/*
 * Tema claro u oscuro, aplicado antes de que se pinte nada: sin esto la
 * aplicacion destellaria en claro al abrir con el tema oscuro. Archivo
 * propio y no un script en linea, para no chocar con una CSP futura.
 * La logica completa vive en src/lib/tema.js; esta es su primera lectura.
 */
;(function () {
  var guardado = null
  try {
    guardado = window.localStorage.getItem('caminando.tema')
  } catch {
    // Sin almacenamiento, tema claro.
  }
  var oscuro = guardado === 'oscuro'
  document.documentElement.dataset.tema = oscuro ? 'oscuro' : 'claro'
})()
