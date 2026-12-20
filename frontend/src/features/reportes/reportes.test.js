import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  anchoGrafico,
  barrasDeSerie,
  esNumerico,
  formatearValor,
  rangoEsteMes,
  rangoEstaSemana,
  rangoHoy,
  rangoMesAnterior,
} from './reportes.js'

describe('atajos de rango', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    // Un miercoles, para que "esta semana" no caiga en el limite del lunes.
    vi.setSystemTime(new Date('2026-09-16T12:00:00'))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('hoy es un solo dia', () => {
    expect(rangoHoy()).toEqual({ desde: '2026-09-16', hasta: '2026-09-16' })
  })

  it('esta semana va del lunes a hoy', () => {
    expect(rangoEstaSemana()).toEqual({ desde: '2026-09-14', hasta: '2026-09-16' })
  })

  it('este mes va del dia 1 a hoy', () => {
    expect(rangoEsteMes()).toEqual({ desde: '2026-09-01', hasta: '2026-09-16' })
  })

  it('mes anterior es el mes calendario completo', () => {
    expect(rangoMesAnterior()).toEqual({ desde: '2026-08-01', hasta: '2026-08-31' })
  })
})

describe('formatearValor', () => {
  it('formatea moneda con el simbolo y dos decimales', () => {
    expect(formatearValor(590, 'MONEDA')).toBe('S/ 590.00')
  })

  it('formatea numero con separador de miles', () => {
    expect(formatearValor(1234, 'NUMERO')).toBe('1,234')
  })

  it('formatea fecha como fecha y hora local', () => {
    expect(formatearValor('2026-09-13T14:05:00Z', 'FECHA')).toMatch(/13\/09\/2026/)
  })

  it('texto y etiqueta se muestran tal cual', () => {
    expect(formatearValor('Anticipo vigente', 'TEXTO')).toBe('Anticipo vigente')
  })

  it('un valor ausente se muestra como raya', () => {
    expect(formatearValor(null, 'MONEDA')).toBe('—')
    expect(formatearValor(undefined, 'TEXTO')).toBe('—')
  })
})

describe('esNumerico', () => {
  it('numero y moneda son numericos; el resto no', () => {
    expect(esNumerico('NUMERO')).toBe(true)
    expect(esNumerico('MONEDA')).toBe(true)
    expect(esNumerico('TEXTO')).toBe(false)
    expect(esNumerico('FECHA')).toBe(false)
  })
})

describe('escala del grafico', () => {
  it('escala cada barra contra el valor mas alto de la serie', () => {
    const serie = [
      { fecha: '2026-09-01', valor: 0 },
      { fecha: '2026-09-02', valor: 50 },
      { fecha: '2026-09-03', valor: 100 },
    ]
    const barras = barrasDeSerie(serie, { alto: 160, margenY: 0, anchoBarra: 18, espacioBarra: 10 })
    expect(barras[0].alto).toBe(0)
    expect(barras[2].alto).toBe(160)
    expect(barras[1].alto).toBeCloseTo(80, 5)
  })

  it('una serie toda en cero no divide entre cero', () => {
    const barras = barrasDeSerie([{ fecha: '2026-09-01', valor: 0 }])
    expect(barras[0].alto).toBe(0)
  })

  it('el ancho del grafico crece con la cantidad de puntos', () => {
    expect(anchoGrafico(3, { anchoBarra: 18, espacioBarra: 10 })).toBe(84)
    expect(anchoGrafico(0, { anchoBarra: 18, espacioBarra: 10 })).toBe(28)
  })
})
