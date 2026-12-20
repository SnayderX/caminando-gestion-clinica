import { describe, expect, it } from 'vitest'
import { importesDeCuotas, validarDatosPaquete, vencimientosPropuestos, describirProcedimientos } from './datosPaquete.js'

describe('datosPaquete', () => {
  it('propone vencimientos mensuales y ajusta al ultimo dia de un mes corto', () => {
    expect(vencimientosPropuestos('2026-10-09', 3)).toEqual(['2026-10-09', '2026-11-09', '2026-12-09'])
    expect(vencimientosPropuestos('2026-01-31', 3)).toEqual(['2026-01-31', '2026-02-28', '2026-03-31'])
  })

  it('reparte el precio en cuotas iguales con el resto en la ultima, como el backend', () => {
    expect(importesDeCuotas('100.00', 3)).toEqual([33.33, 33.33, 33.34])
    expect(importesDeCuotas(90, 2)).toEqual([45, 45])
  })

  // Varios procedimientos por paquete (decision del 2026-12-10).
  it('no repite un procedimiento y exige sus sesiones', () => {
    const base = { nombre: 'X', precio: '500', numeroCuotas: '1' }
    expect(
      validarDatosPaquete({
        ...base,
        procedimientos: [
          { idProcedimiento: '9', sesiones: '4' },
          { idProcedimiento: '9', sesiones: '2' },
        ],
      }).procedimientos
    ).toMatch(/una sola vez/)
    expect(
      validarDatosPaquete({ ...base, procedimientos: [{ idProcedimiento: '9', sesiones: '' }] }).procedimientos
    ).toBe('Cada procedimiento lleva entre 1 y 100 sesiones.')
    expect(
      describirProcedimientos({
        procedimientos: [
          { procedimiento: { nombre: 'Láser' }, sesiones: 4 },
          { procedimiento: { nombre: 'Curación' }, sesiones: 2 },
        ],
      })
    ).toBe('4 de Láser + 2 de Curación')
  })

  it('valida los rangos del catalogo', () => {
    expect(
      validarDatosPaquete({
        nombre: 'X',
        procedimientos: [{ idProcedimiento: '9', sesiones: '10' }],
        precio: '500',
        numeroCuotas: '5',
      })
    ).toEqual({})
    expect(
      validarDatosPaquete({
        nombre: ' ',
        procedimientos: [{ idProcedimiento: '', sesiones: '0' }],
        precio: '0',
        numeroCuotas: '37',
      })
    ).toEqual({
      nombre: 'Indica el nombre.',
      procedimientos: 'Elige el procedimiento de cada línea.',
      precio: 'Indica un precio mayor que cero.',
      numeroCuotas: 'Entre 1 y 36 cuotas.',
    })
  })
})
