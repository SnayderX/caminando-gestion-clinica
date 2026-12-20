import { describe, expect, it } from 'vitest'
import {
  DATOS_VACIOS,
  datosDesdeProducto,
  datosParaApi,
  etiquetaDeUso,
  minimosDesdeExistencias,
  minimosParaApi,
  seVende,
  validarDatosProducto,
} from './datosProducto.js'

describe('datos del producto', () => {
  it('exige nombre y unidad, y precio solo si se vende', () => {
    expect(validarDatosProducto(DATOS_VACIOS)).toEqual({
      nombre: 'Escribe el nombre del producto.',
      unidad: 'Indica en qué unidad se cuenta (unidad, par, caja, frasco…).',
    })
    expect(validarDatosProducto({ nombre: 'Guantes', unidad: 'par', uso: 'INSUMO', precioVenta: '' })).toEqual({})
    expect(validarDatosProducto({ nombre: 'Crema', unidad: 'frasco', uso: 'VENTA', precioVenta: '' })).toEqual({
      precioVenta: 'Un producto que se vende necesita precio de venta.',
    })
    expect(validarDatosProducto({ nombre: 'Crema', unidad: 'frasco', uso: 'AMBOS', precioVenta: '-1' })).toEqual({
      precioVenta: 'Debe ser un importe en soles, cero o mayor.',
    })
  })

  it('un insumo puro viaja sin precio aunque el formulario lo tenga', () => {
    expect(datosParaApi({ nombre: ' Guantes ', unidad: 'par ', uso: 'INSUMO', precioVenta: '3' })).toEqual({
      nombre: 'Guantes',
      unidad: 'par',
      uso: 'INSUMO',
      precioVenta: null,
    })
    expect(datosParaApi({ nombre: 'Crema', unidad: 'frasco', uso: 'VENTA', precioVenta: '25.5' }).precioVenta).toBe(25.5)
  })

  it('vuelve del detalle al formulario como texto', () => {
    expect(datosDesdeProducto({ nombre: 'Crema', unidad: 'frasco', uso: 'AMBOS', precioVenta: 25 })).toEqual({
      nombre: 'Crema',
      unidad: 'frasco',
      uso: 'AMBOS',
      precioVenta: '25',
    })
    expect(seVende('INSUMO')).toBe(false)
    expect(etiquetaDeUso('AMBOS')).toBe('Insumo y venta')
  })

  it('los minimos van y vienen indexados por sede, y lo vacio cuenta como cero', () => {
    const existencias = [
      { sede: { id: 1, nombre: 'América' }, cantidad: 3, stockMinimo: 5 },
      { sede: { id: 2, nombre: 'Kids' }, cantidad: 0, stockMinimo: 0 },
    ]
    expect(minimosDesdeExistencias(existencias)).toEqual({ 1: '5', 2: '0' })
    expect(minimosParaApi({ 1: '5', 2: '' })).toEqual([
      { idSede: 1, stockMinimo: 5 },
      { idSede: 2, stockMinimo: 0 },
    ])
  })
})
