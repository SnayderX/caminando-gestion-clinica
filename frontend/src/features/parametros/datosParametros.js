/**
 * Ayudas puras del formulario de parámetros (RF-13, ADR-112). Los topes son
 * los mismos que exige el backend; aquí solo evitan un viaje que va a fallar.
 */

export const UMBRAL_MINIMO = 1
export const UMBRAL_MAXIMO = 50
export const MESES_MINIMO = 1
export const MESES_MAXIMO = 60
export const DIAS_CUOTA_MINIMO = 0
export const DIAS_CUOTA_MAXIMO = 60

export const DATOS_VACIOS = { umbralInasistencias: '', mesesInasistencias: '', diasAvisoCuota: '' }

/** Del detalle de la API a los campos del formulario (texto, para que se edite sin saltos). */
export function datosDesdeParametros(parametros) {
  return {
    umbralInasistencias: String(parametros.umbralInasistencias),
    mesesInasistencias: String(parametros.mesesInasistencias),
    diasAvisoCuota: String(parametros.diasAvisoCuota),
  }
}

/** De los campos al cuerpo de la petición: enteros. */
export function datosParaApi(datos) {
  return {
    umbralInasistencias: Number.parseInt(datos.umbralInasistencias, 10),
    mesesInasistencias: Number.parseInt(datos.mesesInasistencias, 10),
    diasAvisoCuota: Number.parseInt(datos.diasAvisoCuota, 10),
  }
}

/** @returns {Record<string, string>} mensaje por campo inválido; vacío si todo va bien */
export function validarDatosParametros(datos) {
  const errores = {}
  const umbral = enteroDe(datos.umbralInasistencias)
  if (umbral === null || umbral < UMBRAL_MINIMO || umbral > UMBRAL_MAXIMO) {
    errores.umbralInasistencias = `Indica un número entero entre ${UMBRAL_MINIMO} y ${UMBRAL_MAXIMO}.`
  }
  const meses = enteroDe(datos.mesesInasistencias)
  if (meses === null || meses < MESES_MINIMO || meses > MESES_MAXIMO) {
    errores.mesesInasistencias = `Indica un número entero entre ${MESES_MINIMO} y ${MESES_MAXIMO}.`
  }
  const dias = enteroDe(datos.diasAvisoCuota)
  if (dias === null || dias < DIAS_CUOTA_MINIMO || dias > DIAS_CUOTA_MAXIMO) {
    errores.diasAvisoCuota = `Indica un número entero entre ${DIAS_CUOTA_MINIMO} y ${DIAS_CUOTA_MAXIMO}.`
  }
  return errores
}

/** Devuelve el mismo objeto sin la clave indicada, para limpiar el error de un campo al corregirlo. */
export function sinElCampo(errores, clave) {
  if (!(clave in errores)) return errores
  const copia = { ...errores }
  delete copia[clave]
  return copia
}

function enteroDe(texto) {
  const limpio = String(texto ?? '').trim()
  if (!/^\d+$/.test(limpio)) return null
  return Number.parseInt(limpio, 10)
}
