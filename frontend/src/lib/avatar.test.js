import { describe, expect, it } from 'vitest'
import { TONOS_AVATAR, tonoAvatar } from './avatar.js'

describe('tonoAvatar', () => {
  it('da siempre el mismo tono al mismo nombre, sin importar mayusculas ni espacios', () => {
    expect(tonoAvatar('Ana Quispe')).toBe(tonoAvatar('  ana quispe '))
  })

  it('reparte los nombres entre los tonos de la paleta', () => {
    const nombres = [
      'Ana',
      'Luis',
      'Rosa',
      'Carmen',
      'Fernando',
      'Pedro',
      'Lucia',
      'Jorge',
      'Elena',
      'Mario',
    ]
    const tonos = new Set(nombres.map(tonoAvatar))
    expect(tonos.size).toBeGreaterThan(3)
    for (const tono of tonos) {
      const numero = Number(tono.replace('avatar--tono-', ''))
      expect(numero).toBeGreaterThanOrEqual(1)
      expect(numero).toBeLessThanOrEqual(TONOS_AVATAR)
    }
  })

  it('sin nombre devuelve un tono valido', () => {
    expect(tonoAvatar(null)).toMatch(/^avatar--tono-[1-8]$/)
  })
})
