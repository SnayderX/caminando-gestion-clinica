import { render } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { vi } from 'vitest'
import { ContextoAuth } from '../features/auth/contextoAuth.js'

/**
 * Ayudas compartidas por las pruebas de componentes.
 *
 * Las pantallas se prueban como las usa una persona: con la API simulada a
 * nivel de `fetch` (no de `api.js`), para que `clienteHttp` y la traduccion
 * de errores formen parte de lo probado.
 */

export const TOKEN_PRUEBA = 'token-de-prueba'

export const RECEPCION = {
  id: 10,
  identificadorAcceso: 'rvargas',
  nombre: 'Rocío Vargas',
  roles: ['RECEPCION'],
  sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }],
}

export const CAJA = {
  id: 12,
  identificadorAcceso: 'mcaja',
  nombre: 'Marta Caja',
  roles: ['CAJA'],
  sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }],
}

export const ADMINISTRADOR = {
  id: 11,
  identificadorAcceso: 'admin',
  nombre: 'Admin Desarrollo',
  roles: ['ADMINISTRADOR'],
  sedes: [],
}

/** Administrador de una sola sede (ADR-123). */
export const JEFE_AREA = {
  id: 13,
  identificadorAcceso: 'jefe.america',
  nombre: 'Julia Jefa',
  roles: ['JEFE_AREA'],
  sedes: [{ id: 1, codigo: 'AM', nombre: 'América' }],
}

/** Muestra la ruta actual, para comprobar navegaciones sin renderizar la app entera. */
function Ubicacion() {
  const { pathname, search } = useLocation()
  return <p data-testid="ubicacion">{pathname + search}</p>
}

/**
 * Renderiza un componente dentro de una sesion ya iniciada y un router en
 * memoria. Devuelve lo mismo que `render` mas `sesion` (para inspeccionar
 * `entrar`/`salir`).
 */
export function renderizarConSesion(
  ui,
  { usuario = RECEPCION, token = TOKEN_PRUEBA, ruta = '/', restaurando = false } = {}
) {
  const sesion = {
    usuario,
    token,
    restaurando,
    entrar: vi.fn(),
    salir: vi.fn(),
  }
  const resultado = render(
    <MemoryRouter initialEntries={[ruta]}>
      <ContextoAuth.Provider value={sesion}>
        <Ubicacion />
        {ui}
      </ContextoAuth.Provider>
    </MemoryRouter>
  )
  return { ...resultado, sesion }
}

/** Ruta sin el origen, tal como la escriben los `api.js`: `/api/pacientes?busqueda=ana`. */
function rutaDe(entrada) {
  const url = typeof entrada === 'string' ? entrada : entrada.url
  return url.replace(/^https?:\/\/[^/]+/, '')
}

function respuestaJson(cuerpo, estado = 200) {
  if (cuerpo === undefined || cuerpo === null) {
    return new Response(null, { status: estado })
  }
  return new Response(JSON.stringify(cuerpo), {
    status: estado,
    headers: { 'Content-Type': 'application/json' },
  })
}

/**
 * Sustituye `fetch` por una tabla de rutas.
 *
 * Cada regla es `{ metodo?, ruta, estado?, cuerpo? | responder? }`: `ruta` es
 * una cadena (coincide por prefijo, sin la consulta) o una expresion regular
 * sobre la ruta completa; `responder(peticion)` recibe `{ ruta, metodo,
 * cuerpo }` ya parseado y devuelve `{ estado?, cuerpo? }`. Se aplica la
 * primera regla que coincide. Una peticion sin regla falla la prueba.
 *
 * @returns {{llamadas: Array<{metodo: string, ruta: string, cuerpo: any}>}}
 */
export function simularApi(reglas) {
  const llamadas = []

  vi.spyOn(globalThis, 'fetch').mockImplementation(async (entrada, opciones = {}) => {
    const ruta = rutaDe(entrada)
    const metodo = (opciones.method ?? 'GET').toUpperCase()
    const cuerpo = opciones.body ? JSON.parse(opciones.body) : undefined
    const peticion = { ruta, metodo, cuerpo, senal: opciones.signal }
    llamadas.push(peticion)

    const regla = reglas.find((candidata) => {
      if ((candidata.metodo ?? 'GET').toUpperCase() !== metodo) return false
      if (candidata.ruta instanceof RegExp) return candidata.ruta.test(ruta)
      return ruta.split('?')[0] === candidata.ruta
    })
    if (!regla) {
      throw new Error(`Peticion sin simular: ${metodo} ${ruta}`)
    }

    const resultado = regla.responder ? await regla.responder(peticion) : regla
    return respuestaJson(resultado.cuerpo, resultado.estado ?? 200)
  })

  return { llamadas }
}

/** Cuerpo de error tal como lo devuelve `ManejadorErroresGlobal` del backend. */
export function errorApi(estado, codigo, mensaje, detalles = []) {
  return { estado, cuerpo: { estado, codigo, mensaje, detalles } }
}

/** Pagina tal como la devuelve el backend para los listados paginados. */
export function pagina(contenido, { totalElementos = contenido.length, totalPaginas = 1, numero = 0 } = {}) {
  return { contenido, totalElementos, totalPaginas, numero, tamano: contenido.length }
}
