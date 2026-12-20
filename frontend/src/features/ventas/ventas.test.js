import { describe, expect, it } from 'vitest'
import {
  LINEA_VACIA,
  claseDeEstado,
  etiquetaDeEstado,
  etiquetaDeMetodoPago,
  importeDeLinea,
  nombreDelComprador,
  productosVendibles,
  quitarLinea,
  totalDe,
  validarVenta,
  ventaParaApi,
} from './ventas.js'

const CREMA = { id: 7, nombre: 'Crema', unidad: 'frasco', uso: 'VENTA', precioVenta: 35.5, activo: true }
const TALCO = { id: 8, nombre: 'Talco', unidad: 'frasco', uso: 'AMBOS', precioVenta: 12, activo: true }
const GUANTES = { id: 9, nombre: 'Guantes', unidad: 'par', uso: 'INSUMO', precioVenta: null, activo: true }
const INACTIVA = { id: 10, nombre: 'Vieja', unidad: 'u', uso: 'VENTA', precioVenta: 5, activo: false }
const CATALOGO = [CREMA, TALCO, GUANTES, INACTIVA]

describe('ventas', () => {
  it('solo ofrece lo activo, de venta y con precio (ADR-104)', () => {
    expect(productosVendibles(CATALOGO)).toEqual([CREMA, TALCO])
    expect(productosVendibles(undefined)).toEqual([])
  })

  it('calcula el importe de cada linea y el total con el precio del catalogo', () => {
    const lineas = [
      { idProducto: '7', cantidad: '2' },
      { idProducto: '8', cantidad: '1' },
      { idProducto: '', cantidad: '3' },
      { idProducto: '7', cantidad: 'x' },
    ]
    expect(importeDeLinea(lineas[0], CATALOGO)).toBe(71)
    expect(importeDeLinea(lineas[2], CATALOGO)).toBe(0)
    expect(importeDeLinea(lineas[3], CATALOGO)).toBe(0)
    expect(totalDe(lineas, CATALOGO)).toBe(83)
  })

  it('exige al menos un producto, cantidades enteras positivas y sin repetidos', () => {
    expect(validarVenta({ lineas: [LINEA_VACIA], metodoPago: 'YAPE' })).toEqual({
      lineas: 'Añade al menos un producto.',
    })
    expect(validarVenta({ lineas: [{ idProducto: '7', cantidad: '0' }], metodoPago: 'YAPE' })).toEqual({
      lineas: 'Cada producto necesita una cantidad entera mayor que cero.',
    })
    expect(validarVenta({ lineas: [{ idProducto: '7', cantidad: '1.5' }], metodoPago: 'YAPE' })).toEqual({
      lineas: 'Cada producto necesita una cantidad entera mayor que cero.',
    })
    expect(
      validarVenta({
        lineas: [
          { idProducto: '7', cantidad: '1' },
          { idProducto: '7', cantidad: '2' },
        ],
        metodoPago: '',
      })
    ).toEqual({ lineas: 'Hay un producto repetido.', metodoPago: 'Elige el método de pago.' })
    expect(validarVenta({ lineas: [{ idProducto: '7', cantidad: '1' }], metodoPago: 'YAPE' })).toEqual({})
  })

  it('arma el cuerpo de la API con el paciente opcional y sin las filas vacias', () => {
    expect(
      ventaParaApi(
        {
          paciente: { id: 3, codigo: 'AM-000003' },
          lineas: [
            { idProducto: '7', cantidad: '2' },
            { idProducto: '', cantidad: '1' },
          ],
          metodoPago: 'PLIN',
        },
        '1'
      )
    ).toEqual({ idSede: 1, idPaciente: 3, lineas: [{ idProducto: 7, cantidad: 2 }], metodoPago: 'PLIN' })
    expect(ventaParaApi({ paciente: null, lineas: [], metodoPago: 'EFECTIVO' }, 2).idPaciente).toBeNull()
  })

  it('al quitar la ultima linea deja una vacia para seguir escribiendo', () => {
    expect(quitarLinea([{ idProducto: '7', cantidad: '1' }], 0)).toEqual([LINEA_VACIA])
    expect(quitarLinea([{ idProducto: '7', cantidad: '1' }, LINEA_VACIA], 1)).toEqual([
      { idProducto: '7', cantidad: '1' },
    ])
  })

  it('etiqueta metodos, estados y al comprador sin ficha', () => {
    expect(etiquetaDeMetodoPago('TARJETA_CREDITO')).toBe('Tarjeta de crédito')
    expect(etiquetaDeMetodoPago('TARJETA_DEBITO')).toBe('Tarjeta de débito')
    expect(etiquetaDeEstado('ANULADO')).toBe('Anulada')
    expect(claseDeEstado('REGISTRADO')).toBe('etiqueta--exito')
    expect(nombreDelComprador(null)).toBe('Sin ficha')
    expect(nombreDelComprador({ nombres: 'Ana', apellidos: 'Pérez', codigo: 'AM-1' })).toBe('Ana Pérez')
    expect(nombreDelComprador({ codigo: 'AM-1' })).toBe('AM-1')
  })
})
