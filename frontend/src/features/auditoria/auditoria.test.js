import { describe, expect, it } from 'vitest'
import {
  etiquetaDeAccion,
  etiquetaDeRecurso,
  fechaHace,
  filtrosParaApi,
  filtrosPorDefecto,
  rutaDelRecurso,
  tonoDeAccion,
} from './auditoria.js'

describe('auditoria', () => {
  it('vuelve legibles las acciones y los recursos, conocidos o no', () => {
    expect(etiquetaDeAccion('VENTA_ANULADA')).toBe('Venta anulada')
    expect(etiquetaDeAccion('CITA_ATENCION_REGISTRADA')).toBe(
      'Cita atención registrada'
    )
    expect(etiquetaDeAccion('STOCK_MINIMO_DEFINIDO')).toBe(
      'Stock mínimo definido'
    )
    expect(etiquetaDeRecurso('HISTORIA_CLINICA')).toBe('Historia clínica')
    expect(etiquetaDeRecurso('ALGO_NUEVO')).toBe('Algo nuevo')
    expect(etiquetaDeRecurso(null)).toBe('—')
  })

  it('enlaza al recurso solo si tiene pantalla e identificador', () => {
    expect(rutaDelRecurso('CITA', 7)).toBe('/citas/7')
    expect(rutaDelRecurso('VENTA', 41)).toBe('/ventas/41')
    expect(rutaDelRecurso('HISTORIA_CLINICA', 3)).toBeNull()
    expect(rutaDelRecurso('CITA', null)).toBeNull()
  })

  it('da tono a lo que deshace y a lo que corrige, y deja el resto neutro', () => {
    expect(tonoDeAccion('VENTA_ANULADA')).toBe('etiqueta--error')
    expect(tonoDeAccion('DOCUMENTO_CLINICO_ELIMINADO')).toBe('etiqueta--error')
    expect(tonoDeAccion('CITA_ATENCION_MODIFICADA')).toBe('etiqueta--aviso')
    expect(tonoDeAccion('VENTA_REGISTRADA')).toBe('')
  })

  it('propone los ultimos siete dias y convierte las fechas en instantes con hasta inclusivo', () => {
    const ahora = new Date('2026-09-05T15:00:00')
    expect(fechaHace(0, ahora)).toBe('2026-09-05')
    expect(fechaHace(6, ahora)).toBe('2026-08-30')

    const filtros = filtrosPorDefecto(ahora)
    expect(filtros).toMatchObject({
      desde: '2026-08-30',
      hasta: '2026-09-05',
      accion: '',
      idRecurso: '',
    })

    const api = filtrosParaApi({
      ...filtros,
      identificadorAcceso: '  rvargas ',
      idRecurso: '41',
    })
    expect(api.desde).toBe(new Date('2026-08-30T00:00:00').toISOString())
    expect(api.hasta).toBe(new Date('2026-09-06T00:00:00').toISOString())
    expect(api.identificadorAcceso).toBe('rvargas')
    expect(api.idRecurso).toBe(41)
    expect(api.accion).toBeUndefined()
  })
})
