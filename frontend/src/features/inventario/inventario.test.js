import { describe, expect, it } from 'vitest'
import {
  INSUMO_VACIO,
  claseDeTipoMovimiento,
  describirInsumo,
  etiquetaDeTipoMovimiento,
  formatearCantidadConSigno,
  insumosDesdeApi,
  insumosParaApi,
  motivoDeRechazoInsumos,
  movimientoParaApi,
  quitarInsumo,
  sumarInsumosDe,
  trasladoParaApi,
  validarMovimiento,
  validarTraslado,
} from './inventario.js'

const GUANTES = { id: 7, nombre: 'Guantes', unidad: 'par' }
const ALGODON = { id: 8, nombre: 'Algodón', unidad: 'paquete' }

describe('movimientos', () => {
  it('etiqueta cada tipo y muestra la cantidad con signo', () => {
    expect(etiquetaDeTipoMovimiento('CONSUMO_ATENCION')).toBe('Consumo por atención')
    expect(claseDeTipoMovimiento('ENTRADA')).toBe('etiqueta--exito')
    expect(etiquetaDeTipoMovimiento('OTRO')).toBe('OTRO')
    expect(formatearCantidadConSigno(10)).toBe('+10')
    expect(formatearCantidadConSigno(-3)).toBe('-3')
  })

  it('una entrada exige cantidad positiva; un ajuste admite cero pero no negativo', () => {
    expect(validarMovimiento({ tipo: 'ENTRADA', idProducto: '', cantidad: '0', motivo: ' ' })).toEqual({
      idProducto: 'Elige el producto.',
      cantidad: 'Debe ser mayor que cero.',
      motivo: 'Indica el motivo.',
    })
    expect(validarMovimiento({ tipo: 'AJUSTE', idProducto: '7', cantidad: '0', motivo: 'Conteo' })).toEqual({})
    expect(validarMovimiento({ tipo: 'AJUSTE', idProducto: '7', cantidad: '-1', motivo: 'Conteo' })).toEqual({
      cantidad: 'La cantidad contada no puede ser negativa.',
    })
    expect(validarMovimiento({ tipo: 'SALIDA', idProducto: '7', cantidad: '1.5', motivo: 'x' })).toEqual({
      cantidad: 'Escribe una cantidad entera.',
    })
  })

  it('un traslado necesita otra sede y viaja con numeros', () => {
    expect(validarTraslado({ idProducto: '7', idSedeDestino: '1', cantidad: '2', motivo: 'x' }, 1)).toEqual({
      idSedeDestino: 'La sede de destino debe ser distinta de la de origen.',
    })
    expect(trasladoParaApi({ idProducto: '7', idSedeDestino: '2', cantidad: '2', motivo: ' Refuerzo ' }, '1')).toEqual({
      idProducto: 7,
      idSedeOrigen: 1,
      idSedeDestino: 2,
      cantidad: 2,
      motivo: 'Refuerzo',
    })
    expect(movimientoParaApi({ tipo: 'ENTRADA', idProducto: '7', cantidad: '10', motivo: 'Compra' }, '1')).toEqual({
      tipo: 'ENTRADA',
      idSede: 1,
      idProducto: 7,
      cantidad: 10,
      motivo: 'Compra',
    })
  })
})

describe('insumos', () => {
  it('suma los insumos de los procedimientos elegidos por producto', () => {
    const propuesta = sumarInsumosDe([
      { insumos: [{ producto: GUANTES, cantidad: 2 }] },
      { insumos: [{ producto: GUANTES, cantidad: 1 }, { producto: ALGODON, cantidad: 3 }] },
      { insumos: [] },
    ])
    expect(propuesta).toEqual([
      { idProducto: '7', cantidad: '3' },
      { idProducto: '8', cantidad: '3' },
    ])
    expect(sumarInsumosDe([])).toEqual([])
  })

  it('va y vuelve de la API, ignorando las filas sin producto', () => {
    expect(insumosDesdeApi([{ producto: GUANTES, cantidad: 2 }])).toEqual([{ idProducto: '7', cantidad: '2' }])
    expect(insumosParaApi([{ idProducto: '7', cantidad: '2' }, INSUMO_VACIO])).toEqual([
      { idProducto: 7, cantidad: 2 },
    ])
    expect(quitarInsumo([{ idProducto: '7', cantidad: '2' }, INSUMO_VACIO], 0)).toEqual([INSUMO_VACIO])
  })

  it('rechaza cantidades no enteras y productos repetidos', () => {
    expect(motivoDeRechazoInsumos([{ idProducto: '7', cantidad: '0' }])).toBe(
      'Cada insumo necesita una cantidad entera mayor que cero.'
    )
    expect(
      motivoDeRechazoInsumos([
        { idProducto: '7', cantidad: '1' },
        { idProducto: '7', cantidad: '2' },
      ])
    ).toBe('Hay un producto repetido en los insumos.')
    expect(motivoDeRechazoInsumos([{ idProducto: '7', cantidad: '1' }, INSUMO_VACIO])).toBeNull()
    expect(describirInsumo({ producto: GUANTES, cantidad: 2 })).toBe('2 par · Guantes')
  })
})
