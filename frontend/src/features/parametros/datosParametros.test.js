import { describe, expect, it } from 'vitest'
import {
  datosDesdeParametros,
  datosParaApi,
  sinElCampo,
  validarDatosParametros,
} from './datosParametros.js'

describe('datosParametros', () => {
  it('convierte el detalle a texto para el formulario y de vuelta a enteros para la API', () => {
    const datos = datosDesdeParametros({
      umbralInasistencias: 3,
      mesesInasistencias: 6,
      diasAvisoCuota: 0,
    })
    expect(datos).toEqual({ umbralInasistencias: '3', mesesInasistencias: '6', diasAvisoCuota: '0' })
    expect(
      datosParaApi({ umbralInasistencias: ' 2', mesesInasistencias: '12', diasAvisoCuota: '7' })
    ).toEqual({
      umbralInasistencias: 2,
      mesesInasistencias: 12,
      diasAvisoCuota: 7,
    })
  })

  it('acepta enteros dentro del rango y rechaza vacios, decimales y fuera de rango', () => {
    expect(
      validarDatosParametros({ umbralInasistencias: '1', mesesInasistencias: '60', diasAvisoCuota: '0' })
    ).toEqual({})
    expect(
      validarDatosParametros({ umbralInasistencias: '', mesesInasistencias: '0', diasAvisoCuota: '' })
    ).toEqual({
      umbralInasistencias: 'Indica un número entero entre 1 y 50.',
      mesesInasistencias: 'Indica un número entero entre 1 y 60.',
      diasAvisoCuota: 'Indica un número entero entre 0 y 60.',
    })
    expect(
      validarDatosParametros({ umbralInasistencias: '2.5', mesesInasistencias: '61', diasAvisoCuota: '61' })
    ).toEqual({
      umbralInasistencias: 'Indica un número entero entre 1 y 50.',
      mesesInasistencias: 'Indica un número entero entre 1 y 60.',
      diasAvisoCuota: 'Indica un número entero entre 0 y 60.',
    })
    expect(
      validarDatosParametros({ umbralInasistencias: '51', mesesInasistencias: '6', diasAvisoCuota: '3' })
    ).toEqual({ umbralInasistencias: 'Indica un número entero entre 1 y 50.' })
  })

  it('quita el error de un campo sin tocar los demas', () => {
    const errores = { umbralInasistencias: 'x', mesesInasistencias: 'y' }
    expect(sinElCampo(errores, 'umbralInasistencias')).toEqual({
      mesesInasistencias: 'y',
    })
    expect(sinElCampo(errores, 'otro')).toBe(errores)
  })
})
