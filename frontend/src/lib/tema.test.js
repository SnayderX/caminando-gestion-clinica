import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { temaVigente, useTema } from './tema.js'

function sistema(oscuro) {
  vi.stubGlobal('matchMedia', (consulta) => ({
    matches: oscuro,
    media: consulta,
    addEventListener: () => {},
    removeEventListener: () => {},
  }))
}

describe('tema', () => {
  beforeEach(() => {
    window.localStorage.clear()
    delete document.documentElement.dataset.tema
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('arranca en claro aunque el sistema este en oscuro (decision del 2026-12-09)', () => {
    sistema(true)
    expect(temaVigente()).toBe('claro')
  })

  it('al alternar lo aplica en <html> y lo recuerda', () => {
    sistema(false)
    const { result } = renderHook(() => useTema())
    expect(result.current.tema).toBe('claro')

    act(() => result.current.alternar())

    expect(result.current.tema).toBe('oscuro')
    expect(document.documentElement.dataset.tema).toBe('oscuro')
    expect(window.localStorage.getItem('caminando.tema')).toBe('oscuro')
    expect(temaVigente()).toBe('oscuro')
  })
})
