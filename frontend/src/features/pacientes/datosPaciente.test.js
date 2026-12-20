import { describe, expect, it } from 'vitest'
import { DATOS_VACIOS, codigosArchivoAnterior, datosParaApi, documentoDe, validarDatosPaciente } from './datosPaciente.js'

// Carnet de extranjeria (decision del 2026-12-10).
describe('documento del paciente', () => {
  it('el DNI son 8 dígitos y el carnet de 9 a 12 letras o dígitos', () => {
    expect(validarDatosPaciente({ ...DATOS_VACIOS, dni: '1234567' }).dni).toBe(
      'El DNI debe tener 8 dígitos.'
    )
    expect(
      validarDatosPaciente({ ...DATOS_VACIOS, tipoDocumento: 'CARNET_EXTRANJERIA', dni: '12345678' }).dni
    ).toBe('El carnet de extranjería debe tener de 9 a 12 letras o dígitos.')
    expect(
      validarDatosPaciente({ ...DATOS_VACIOS, tipoDocumento: 'CARNET_EXTRANJERIA', dni: '00123456a' })
    ).toEqual({})
  })

  it('el carnet viaja en mayúsculas con su tipo', () => {
    expect(
      datosParaApi({ ...DATOS_VACIOS, tipoDocumento: 'CARNET_EXTRANJERIA', dni: ' 00123456a ' })
    ).toMatchObject({ tipoDocumento: 'CARNET_EXTRANJERIA', dni: '00123456A' })
  })

  it('se muestra con su sigla', () => {
    expect(documentoDe({ dni: '40404040' })).toBe('DNI 40404040')
    expect(documentoDe({ dni: '001234567', tipoDocumento: 'CARNET_EXTRANJERIA' })).toBe('CE 001234567')
    expect(documentoDe({ dni: null })).toBeNull()
  })
})

describe('codigosArchivoAnterior', () => {
  it('separa el codigo de su sede, y varios si la persona tenia mas de una ficha', () => {
    expect(codigosArchivoAnterior(null)).toEqual([])
    expect(codigosArchivoAnterior('M-592 (América)')).toEqual([{ codigo: 'M-592', sede: 'América' }])
    expect(codigosArchivoAnterior('M-592 (América) / Q-12 (Kids)')).toEqual([
      { codigo: 'M-592', sede: 'América' },
      { codigo: 'Q-12', sede: 'Kids' },
    ])
    expect(codigosArchivoAnterior('M-592')).toEqual([{ codigo: 'M-592', sede: null }])
  })
})
