import { afterEach, describe, expect, it, vi } from 'vitest'
import { listarProcedimientos } from './api.js'

describe('listarProcedimientos', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('ordena por nombre con los números en su orden natural (2026-12-16)', async () => {
    const nombres = ['QUIROPODIA #10 DE PAQUETE', 'QUIROPODIA #2 DE PAQUETE', 'ATENCIÓN', 'QUIROPODIA #1 DE PAQUETE']
    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        new Response(JSON.stringify(nombres.map((nombre, id) => ({ id, nombre }))), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        })
      )
    )

    const lista = await listarProcedimientos({}, 'token')

    expect(lista.map((uno) => uno.nombre)).toEqual([
      'ATENCIÓN',
      'QUIROPODIA #1 DE PAQUETE',
      'QUIROPODIA #2 DE PAQUETE',
      'QUIROPODIA #10 DE PAQUETE',
    ])
  })
})
