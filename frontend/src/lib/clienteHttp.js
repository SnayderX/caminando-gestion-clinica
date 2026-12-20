/**
 * Cliente HTTP de la API de Caminando.
 *
 * El token viaja siempre en la cabecera `Authorization` y nunca en cookies
 * (ADR-054). Los errores de la API llegan con el cuerpo uniforme
 * `{ instante, estado, codigo, mensaje, ruta, detalles }` y aqui se convierten
 * en `ErrorApi` para que las pantallas no tengan que interpretar la respuesta.
 */

const URL_BASE = (
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080'
).replace(/\/$/, '')

/** Codigos propios del frontend, para fallos que no llegan a producir respuesta. */
export const CODIGO_SIN_CONEXION = 'sin_conexion'
export const CODIGO_RESPUESTA_INESPERADA = 'respuesta_inesperada'

export class ErrorApi extends Error {
  constructor({ estado, codigo, mensaje, detalles = [] }) {
    super(mensaje)
    this.name = 'ErrorApi'
    this.estado = estado
    this.codigo = codigo
    this.detalles = detalles
  }

  get esNoAutenticado() {
    return this.estado === 401
  }
}

async function leerCuerpo(respuesta) {
  const texto = await respuesta.text()
  if (!texto) return null
  try {
    return JSON.parse(texto)
  } catch {
    return null
  }
}

/**
 * Ejecuta una peticion contra la API.
 *
 * @param {string} ruta ruta absoluta de la API, por ejemplo `/api/auth/yo`
 * @param {{metodo?: string, cuerpo?: unknown, token?: string, senal?: AbortSignal}} opciones
 */
export async function peticion(
  ruta,
  { metodo = 'GET', cuerpo, token, senal } = {}
) {
  const cabeceras = { Accept: 'application/json' }
  if (cuerpo !== undefined) cabeceras['Content-Type'] = 'application/json'
  if (token) cabeceras.Authorization = `Bearer ${token}`

  let respuesta
  try {
    respuesta = await fetch(`${URL_BASE}${ruta}`, {
      method: metodo,
      headers: cabeceras,
      body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
      signal: senal,
    })
  } catch (causa) {
    if (causa?.name === 'AbortError') throw causa
    throw new ErrorApi({
      estado: 0,
      codigo: CODIGO_SIN_CONEXION,
      mensaje: 'No se pudo contactar con el servidor.',
    })
  }

  const datos = await leerCuerpo(respuesta)

  if (!respuesta.ok) {
    throw new ErrorApi({
      estado: respuesta.status,
      codigo: datos?.codigo ?? CODIGO_RESPUESTA_INESPERADA,
      mensaje: datos?.mensaje ?? 'La operación no se pudo completar.',
      detalles: datos?.detalles ?? [],
    })
  }

  return datos
}

/** Envuelve el `fetch` para que un fallo de red produzca siempre un `ErrorApi`. */
async function enviar(ruta, opciones) {
  try {
    return await fetch(`${URL_BASE}${ruta}`, opciones)
  } catch (causa) {
    if (causa?.name === 'AbortError') throw causa
    throw new ErrorApi({
      estado: 0,
      codigo: CODIGO_SIN_CONEXION,
      mensaje: 'No se pudo contactar con el servidor.',
    })
  }
}

/** Convierte una respuesta fallida en `ErrorApi`, leyendo el cuerpo uniforme. */
async function errorDe(respuesta) {
  const datos = await leerCuerpo(respuesta)
  return new ErrorApi({
    estado: respuesta.status,
    codigo: datos?.codigo ?? CODIGO_RESPUESTA_INESPERADA,
    mensaje: datos?.mensaje ?? 'La operación no se pudo completar.',
    detalles: datos?.detalles ?? [],
  })
}

/**
 * Envia un formulario multipart, para subir archivos.
 *
 * El navegador fija el `Content-Type` con su propio delimitador, de modo que
 * aqui no se toca esa cabecera.
 *
 * @param {string} ruta ruta absoluta de la API
 * @param {{formulario: FormData, token?: string, senal?: AbortSignal}} opciones
 */
export async function peticionMultipart(ruta, { formulario, token, senal }) {
  const cabeceras = { Accept: 'application/json' }
  if (token) cabeceras.Authorization = `Bearer ${token}`

  const respuesta = await enviar(ruta, {
    method: 'POST',
    headers: cabeceras,
    body: formulario,
    signal: senal,
  })

  if (!respuesta.ok) throw await errorDe(respuesta)
  return leerCuerpo(respuesta)
}

/**
 * Descarga un archivo de la API.
 *
 * El contenido no se puede pedir con un enlace normal porque el token viaja en
 * la cabecera (ADR-054): se trae aqui y la pantalla decide que hacer con el.
 *
 * @returns {Promise<Blob>} contenido del archivo
 */
export async function peticionArchivo(ruta, { token, senal } = {}) {
  const cabeceras = {}
  if (token) cabeceras.Authorization = `Bearer ${token}`

  const respuesta = await enviar(ruta, { headers: cabeceras, signal: senal })

  if (!respuesta.ok) throw await errorDe(respuesta)
  return respuesta.blob()
}
