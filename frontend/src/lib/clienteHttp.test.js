import { describe, expect, it, vi } from 'vitest'
import { simularApi } from '../pruebas/utilidades.jsx'
import {
  CODIGO_RESPUESTA_INESPERADA,
  CODIGO_SIN_CONEXION,
  ErrorApi,
  peticion,
} from './clienteHttp.js'

describe('peticion', () => {
  it('envia el token y devuelve el JSON de una respuesta correcta', async () => {
    const { llamadas } = simularApi([
      { ruta: '/api/sedes', cuerpo: [{ id: 1, codigo: 'AM' }] },
    ])

    const datos = await peticion('/api/sedes', { token: 'abc' })

    expect(datos).toEqual([{ id: 1, codigo: 'AM' }])
    expect(llamadas).toHaveLength(1)
    expect(llamadas[0].ruta).toBe('/api/sedes')
    const opciones = globalThis.fetch.mock.calls[0][1]
    expect(opciones.headers.Authorization).toBe('Bearer abc')
    expect(opciones.headers['Content-Type']).toBeUndefined()
  })

  it('serializa el cuerpo como JSON en las escrituras', async () => {
    const { llamadas } = simularApi([
      { metodo: 'POST', ruta: '/api/pacientes', estado: 201, cuerpo: { id: 5 } },
    ])

    const creado = await peticion('/api/pacientes', {
      metodo: 'POST',
      cuerpo: { dni: '12345678' },
    })

    expect(creado).toEqual({ id: 5 })
    expect(llamadas[0].cuerpo).toEqual({ dni: '12345678' })
    expect(globalThis.fetch.mock.calls[0][1].headers['Content-Type']).toBe('application/json')
  })

  it('traduce un error del backend a ErrorApi con su codigo y detalles', async () => {
    simularApi([
      {
        metodo: 'POST',
        ruta: '/api/pacientes',
        estado: 409,
        cuerpo: { estado: 409, codigo: 'dni_duplicado', mensaje: 'Ya existe.', detalles: ['dni'] },
      },
    ])

    const error = await peticion('/api/pacientes', { metodo: 'POST', cuerpo: {} }).catch((e) => e)

    expect(error).toBeInstanceOf(ErrorApi)
    expect(error.estado).toBe(409)
    expect(error.codigo).toBe('dni_duplicado')
    expect(error.message).toBe('Ya existe.')
    expect(error.detalles).toEqual(['dni'])
    expect(error.esNoAutenticado).toBe(false)
  })

  it('marca como no autenticado un 401 y usa un codigo estable si el cuerpo no trae uno', async () => {
    simularApi([{ ruta: '/api/auth/yo', estado: 401, cuerpo: null }])

    const error = await peticion('/api/auth/yo').catch((e) => e)

    expect(error.esNoAutenticado).toBe(true)
    expect(error.codigo).toBe(CODIGO_RESPUESTA_INESPERADA)
  })

  it('convierte un fallo de red en el codigo sin_conexion', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'))

    const error = await peticion('/api/sedes').catch((e) => e)

    expect(error).toBeInstanceOf(ErrorApi)
    expect(error.codigo).toBe(CODIGO_SIN_CONEXION)
    expect(error.estado).toBe(0)
  })

  it('deja pasar el aborto tal cual, para que quien consulta lo ignore', async () => {
    const aborto = new DOMException('Abortada', 'AbortError')
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(aborto)

    await expect(peticion('/api/sedes')).rejects.toBe(aborto)
  })
})
