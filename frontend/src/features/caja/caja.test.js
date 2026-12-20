import { describe, expect, it } from 'vitest'
import {
  describirDiferencia,
  diferenciaDe,
  primerDiaDelMes,
  validarCierre,
} from './caja.js'

describe('caja.js', () => {
  it('describe la diferencia con texto ademas de color: cuadra, faltan o sobran', () => {
    expect(describirDiferencia(0)).toEqual({ texto: 'Cuadra', clase: 'etiqueta--exito' })
    expect(describirDiferencia('0.00').texto).toBe('Cuadra')
    expect(describirDiferencia(-5.5)).toEqual({ texto: 'Faltan S/ 5.50', clase: 'etiqueta--error' })
    expect(describirDiferencia(12)).toEqual({ texto: 'Sobran S/ 12.00', clase: 'etiqueta--aviso' })
  })

  it('calcula la diferencia con lo escrito, admitiendo coma decimal, y nada si esta vacio', () => {
    expect(diferenciaDe('', '100')).toBeNull()
    expect(diferenciaDe('abc', '100')).toBeNull()
    expect(diferenciaDe('95', '100')).toBe(-5)
    expect(diferenciaDe('100,50', '100')).toBe(0.5)
  })

  it('exige un efectivo contado no negativo', () => {
    expect(validarCierre('')).toMatch(/cuánto efectivo/)
    expect(validarCierre('-1')).toMatch(/negativo/)
    expect(validarCierre('0')).toBeNull()
  })

  it('el primer dia del mes conserva año y mes', () => {
    expect(primerDiaDelMes('2026-09-13')).toBe('2026-09-01')
  })
})
