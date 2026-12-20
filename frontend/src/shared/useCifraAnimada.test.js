import { renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useCifraAnimada } from './useCifraAnimada.js'

function conMovimientoReducido(reducido) {
  vi.stubGlobal('matchMedia', (consulta) => ({ matches: reducido, media: consulta }))
}

describe('useCifraAnimada', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('sube desde cero hasta la cifra', async () => {
    conMovimientoReducido(false)
    // Cada cuadro llega ya pasada la animacion: la prueba no depende del reloj.
    vi.stubGlobal('requestAnimationFrame', (paso) => setTimeout(() => paso(performance.now() + 1000), 0))
    const { result } = renderHook(() => useCifraAnimada(12))

    expect(result.current).toBe(0)
    await waitFor(() => expect(result.current).toBe(12))
  })

  it('con «reducir movimiento» muestra la cifra de una vez, y lo que no es número pasa tal cual', () => {
    conMovimientoReducido(true)
    expect(renderHook(() => useCifraAnimada(12)).result.current).toBe(12)
    expect(renderHook(() => useCifraAnimada(null)).result.current).toBeNull()
  })
})
