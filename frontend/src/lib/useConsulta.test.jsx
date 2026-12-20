import { act, renderHook, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { ErrorApi } from './clienteHttp.js'
import { useConsulta } from './useConsulta.js'

/** Promesa que se resuelve desde fuera, para controlar el orden de las respuestas. */
function diferida() {
  let resolver
  let rechazar
  const promesa = new Promise((res, rej) => {
    resolver = res
    rechazar = rej
  })
  return { promesa, resolver, rechazar }
}

describe('useConsulta', () => {
  it('carga al montar y expone los datos', async () => {
    const cargar = vi.fn().mockResolvedValue({ id: 1 })

    const { result } = renderHook(() => useConsulta(cargar, [1]))

    expect(result.current.cargando).toBe(true)
    expect(result.current.datos).toBeNull()
    await waitFor(() => expect(result.current.cargando).toBe(false))
    expect(result.current.datos).toEqual({ id: 1 })
    expect(result.current.error).toBeNull()
    expect(cargar).toHaveBeenCalledTimes(1)
    expect(cargar.mock.calls[0][0]).toBeInstanceOf(AbortSignal)
  })

  it('traduce el fallo con el traductor de la feature y deja los datos en nulo', async () => {
    const cargar = vi
      .fn()
      .mockRejectedValue(new ErrorApi({ estado: 404, codigo: 'x_no_encontrado', mensaje: 'No.' }))
    const traducir = vi.fn(() => ({ mensaje: 'Traducido.', detalles: [] }))

    const { result } = renderHook(() => useConsulta(cargar, [1], { traducir }))

    await waitFor(() => expect(result.current.cargando).toBe(false))
    expect(result.current.error).toEqual({ mensaje: 'Traducido.', detalles: [] })
    expect(result.current.datos).toBeNull()
    expect(traducir).toHaveBeenCalledWith(expect.any(ErrorApi))
  })

  it('al cambiar las dependencias aborta la anterior, vuelve a cargar y descarta la respuesta vieja', async () => {
    const primera = diferida()
    const segunda = diferida()
    const senales = []
    const cargar = vi.fn((senal) => {
      senales.push(senal)
      return senales.length === 1 ? primera.promesa : segunda.promesa
    })

    const { result, rerender } = renderHook(({ id }) => useConsulta(cargar, [id]), {
      initialProps: { id: 1 },
    })

    // El hook llama a `cargar` en una microtarea: hay que dejarla correr.
    await act(async () => {})
    rerender({ id: 2 })
    await act(async () => {})

    expect(senales[0].aborted).toBe(true)
    expect(result.current.cargando).toBe(true)

    // La respuesta de la consulta superada llega tarde: no debe pisar nada.
    await act(async () => {
      primera.resolver('vieja')
    })
    expect(result.current.datos).toBeNull()
    expect(result.current.cargando).toBe(true)

    await act(async () => {
      segunda.resolver('nueva')
    })
    expect(result.current.datos).toBe('nueva')
    expect(result.current.cargando).toBe(false)
  })

  it('ignora el aborto como error', async () => {
    const cargar = vi.fn().mockRejectedValue(new DOMException('Abortada', 'AbortError'))

    const { result } = renderHook(() => useConsulta(cargar, [1]))

    // Sin respuesta valida ni error: sigue "cargando", como cuando se desmonta.
    await act(async () => {})
    expect(result.current.error).toBeNull()
    expect(result.current.cargando).toBe(true)
  })

  it('con activa=false no consulta nada y no esta cargando', async () => {
    const cargar = vi.fn()

    const { result } = renderHook(() => useConsulta(cargar, [1], { activa: false }))

    await act(async () => {})
    expect(cargar).not.toHaveBeenCalled()
    expect(result.current).toMatchObject({ datos: null, error: null, cargando: false })
  })

  it('actualizar reemplaza o transforma los datos vigentes sin volver a pedirlos', async () => {
    const cargar = vi.fn().mockResolvedValue({ activo: true })

    const { result } = renderHook(() => useConsulta(cargar, [1]))
    await waitFor(() => expect(result.current.cargando).toBe(false))

    act(() => result.current.actualizar({ activo: false }))
    expect(result.current.datos).toEqual({ activo: false })

    act(() => result.current.actualizar((previos) => ({ ...previos, nombre: 'Ana' })))
    expect(result.current.datos).toEqual({ activo: false, nombre: 'Ana' })
    expect(cargar).toHaveBeenCalledTimes(1)
  })

  it('recargar repite la misma consulta', async () => {
    const cargar = vi.fn().mockResolvedValueOnce('uno').mockResolvedValueOnce('dos')

    const { result } = renderHook(() => useConsulta(cargar, [1]))
    await waitFor(() => expect(result.current.datos).toBe('uno'))

    act(() => result.current.recargar())
    expect(result.current.cargando).toBe(true)
    await waitFor(() => expect(result.current.datos).toBe('dos'))
    expect(cargar).toHaveBeenCalledTimes(2)
  })

  it('con conservarAlRecargar sigue mostrando los datos mientras recarga, pero no al cambiar de pedido (2026-12-16)', async () => {
    const segunda = diferida()
    const tercera = diferida()
    const cargar = vi
      .fn()
      .mockResolvedValueOnce('uno')
      .mockReturnValueOnce(segunda.promesa)
      .mockReturnValueOnce(tercera.promesa)

    const { result, rerender } = renderHook(
      ({ dia }) => useConsulta(cargar, [dia], { conservarAlRecargar: true }),
      { initialProps: { dia: 1 } }
    )
    await waitFor(() => expect(result.current.datos).toBe('uno'))

    act(() => result.current.recargar())
    expect(result.current.cargando).toBe(false)
    expect(result.current.datos).toBe('uno')
    await act(async () => segunda.resolver('dos'))
    expect(result.current.datos).toBe('dos')

    // Otro dia es otro pedido: no se muestran los datos del anterior.
    rerender({ dia: 2 })
    expect(result.current.cargando).toBe(true)
    expect(result.current.datos).toBeNull()
    await act(async () => tercera.resolver('tres'))
    expect(result.current.datos).toBe('tres')
  })

  it('aborta la consulta en curso al desmontar', async () => {
    let senal
    const cargar = vi.fn((s) => {
      senal = s
      return new Promise(() => {})
    })

    const { unmount } = renderHook(() => useConsulta(cargar, [1]))
    await act(async () => {})
    unmount()

    expect(senal.aborted).toBe(true)
  })
})
