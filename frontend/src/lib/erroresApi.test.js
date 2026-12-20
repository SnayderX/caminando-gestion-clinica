import { describe, expect, it } from 'vitest'
import { CODIGO_SIN_CONEXION, ErrorApi } from './clienteHttp.js'
import { describirErrorApi, MENSAJES_COMUNES } from './erroresApi.js'

function errorCon(codigo, mensaje = 'Mensaje del backend.', detalles = []) {
  return new ErrorApi({ estado: 400, codigo, mensaje, detalles })
}

describe('describirErrorApi', () => {
  it('usa el mensaje comun cuando el codigo es compartido', () => {
    expect(describirErrorApi(errorCon('acceso_denegado'))).toEqual({
      mensaje: MENSAJES_COMUNES.acceso_denegado,
      detalles: [],
    })
    expect(describirErrorApi(errorCon(CODIGO_SIN_CONEXION)).mensaje).toBe(
      MENSAJES_COMUNES[CODIGO_SIN_CONEXION]
    )
  })

  it('da prioridad al mensaje propio de la feature sobre el comun', () => {
    const resultado = describirErrorApi(errorCon('sede_no_encontrada'), {
      sede_no_encontrada: 'Alguna de las sedes elegidas ya no existe.',
    })

    expect(resultado.mensaje).toBe('Alguna de las sedes elegidas ya no existe.')
  })

  it('admite un mensaje propio en forma de funcion, para reusar el texto del backend', () => {
    const resultado = describirErrorApi(errorCon('documento_invalido', 'Supera 10 MB.'), {
      documento_invalido: (error) => ({ mensaje: error.message, detalles: [] }),
    })

    expect(resultado).toEqual({ mensaje: 'Supera 10 MB.', detalles: [] })
  })

  it('cae al mensaje y detalles del backend para un codigo desconocido', () => {
    const resultado = describirErrorApi(
      errorCon('solicitud_invalida', 'La solicitud no es válida.', ['dni: es obligatorio'])
    )

    expect(resultado).toEqual({
      mensaje: 'La solicitud no es válida.',
      detalles: ['dni: es obligatorio'],
    })
  })

  it('responde con un generico ante algo que no es un error de la API', () => {
    expect(describirErrorApi(new TypeError('x'))).toEqual({
      mensaje: 'La operación no se pudo completar.',
      detalles: [],
    })
  })
})
