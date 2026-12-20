import { describe, expect, it } from 'vitest'
import { calcularImc, hayAntecedentes, numeroONulo } from './historia.js'

describe('numeroONulo', () => {
  it('convierte lo escrito en numero, con punto o con coma', () => {
    expect(numeroONulo('65.5')).toBe(65.5)
    expect(numeroONulo(' 1,62 ')).toBe(1.62)
    expect(numeroONulo('80')).toBe(80)
  })

  it('vacio es nulo', () => {
    expect(numeroONulo('')).toBeNull()
    expect(numeroONulo('   ')).toBeNull()
    expect(numeroONulo(null)).toBeNull()
  })

  it('lo que no es un numero viaja tal cual para que el backend lo rechace', () => {
    expect(numeroONulo('sesenta')).toBe('sesenta')
  })
})

describe('calcularImc', () => {
  it('es el peso entre la estatura al cuadrado, con un decimal', () => {
    expect(calcularImc(65.5, 1.62)).toBe(25)
    expect(calcularImc(80, 1.75)).toBe(26.1)
    expect(calcularImc('80', '1,75')).toBe(26.1)
  })

  it('sin peso o sin estatura no hay IMC', () => {
    expect(calcularImc(null, 1.62)).toBeNull()
    expect(calcularImc(65.5, null)).toBeNull()
    expect(calcularImc('', '')).toBeNull()
    expect(calcularImc('sesenta', 1.62)).toBeNull()
    expect(calcularImc(65.5, 0)).toBeNull()
  })
})

describe('hayAntecedentes', () => {
  const VACIOS = { condiciones: [], alergias: [] }

  it('solo con peso o solo con estatura ya hay antecedentes', () => {
    expect(hayAntecedentes(VACIOS)).toBe(false)
    expect(hayAntecedentes({ ...VACIOS, peso: 65.5 })).toBe(true)
    expect(hayAntecedentes({ ...VACIOS, estatura: 1.62 })).toBe(true)
  })
})
