import { describe, expect, it } from 'vitest'
import {
  formatearCelular,
  coincide,
  normalizar,
  ordenarPorNombreYActivo,
  pluralDe,
} from './texto.js'

describe('texto', () => {
  it('normaliza tildes y mayusculas para comparar', () => {
    expect(normalizar('  Podología ')).toBe('podologia')
    expect(normalizar(null)).toBe('')
  })

  it('coincide sin distinguir tildes, en cualquiera de los campos, y con busqueda vacia siempre', () => {
    expect(coincide('podo', 'Luis Mendoza', ['Podología'])).toBe(true)
    expect(coincide('MENDOZA', 'Luis Mendoza')).toBe(true)
    expect(coincide('fisio', 'Luis Mendoza', ['Podología'])).toBe(false)
    expect(coincide('', 'lo que sea')).toBe(true)
    expect(coincide('x', null, undefined)).toBe(false)
  })

  it('ordena por nombre con los inactivos al final', () => {
    const ordenados = ordenarPorNombreYActivo(
      [
        { nombre: 'Zoe', activo: true },
        { nombre: 'Ana', activo: false },
        { nombre: 'Álvaro', activo: true },
      ],
      (uno) => uno.nombre
    )
    expect(ordenados.map((uno) => uno.nombre)).toEqual(['Álvaro', 'Zoe', 'Ana'])
  })

  it('pluraliza la unidad salvo con una sola', () => {
    expect(pluralDe('unidad', 7)).toBe('unidades')
    expect(pluralDe('frasco', 4)).toBe('frascos')
    expect(pluralDe('par', 1)).toBe('par')
    expect(pluralDe('par', -3)).toBe('pares')
    expect(pluralDe('unidades', 2)).toBe('unidades')
  })
})

describe('formatearCelular (2026-12-14)', () => {
  it('separa el peruano de tres en tres y deja igual el extranjero y lo vacio', () => {
    expect(formatearCelular('987654321')).toBe('987 654 321')
    expect(formatearCelular('+5491123456789')).toBe('+5491123456789')
    expect(formatearCelular(null)).toBeNull()
    expect(formatearCelular(undefined)).toBeUndefined()
  })
})
