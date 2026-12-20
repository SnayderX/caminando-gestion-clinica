import { describe, expect, it } from 'vitest'
import {
  LINEA_VACIA,
  cambiarLinea,
  describirLinea,
  lineasCompletas,
  motivoDeRechazo,
  productosDeLaReceta,
  quitarLinea,
  recetaParaApi,
} from './recetas.js'

const IBUPROFENO = {
  medicamento: 'Ibuprofeno 400 mg',
  dosis: '1 tableta',
  frecuencia: 'cada 8 horas',
  duracion: '5 días',
}

describe('formulario de receta', () => {
  it('ignora las filas sin medicamento y exige al menos una', () => {
    expect(lineasCompletas([IBUPROFENO, LINEA_VACIA])).toEqual([IBUPROFENO])
    expect(motivoDeRechazo({ lineas: [LINEA_VACIA], indicaciones: 'Reposo' })).toBe(
      'Indica al menos un medicamento.'
    )
    expect(motivoDeRechazo({ lineas: [IBUPROFENO], indicaciones: '' })).toBeNull()
  })

  it('viaja con nulos donde no hay texto y sin las filas vacias', () => {
    const cuerpo = recetaParaApi({
      lineas: [{ ...IBUPROFENO, dosis: '  ' }, LINEA_VACIA, { ...LINEA_VACIA, medicamento: ' Crema ' }],
      indicaciones: ' ',
      recomendaciones: ' Mantener el pie seco ',
    })
    expect(cuerpo).toEqual({
      lineas: [
        {
          medicamento: 'Ibuprofeno 400 mg',
          dosis: null,
          frecuencia: 'cada 8 horas',
          duracion: '5 días',
          idProducto: null,
          cantidad: null,
        },
        { medicamento: 'Crema', dosis: null, frecuencia: null, duracion: null, idProducto: null, cantidad: null },
      ],
      indicaciones: null,
      recomendaciones: 'Mantener el pie seco',
    })
  })

  // Receta con productos de venta (decision del 2026-12-10).
  it('un producto de venta viaja con su id, su cantidad y el nombre del catálogo', () => {
    const cuerpo = recetaParaApi(
      { lineas: [{ ...LINEA_VACIA, idProducto: '7', cantidad: '2' }], indicaciones: '', recomendaciones: '' },
      [{ id: 7, nombre: 'Crema podológica' }]
    )
    expect(cuerpo.lineas).toEqual([
      { medicamento: 'Crema podológica', dosis: null, frecuencia: null, duracion: null, idProducto: 7, cantidad: 2 },
    ])
    expect(
      motivoDeRechazo({ lineas: [{ ...LINEA_VACIA, idProducto: '7', cantidad: '0' }], indicaciones: '' })
    ).toBe('La cantidad de cada producto debe ser un número entero mayor que cero.')
    expect(
      productosDeLaReceta({
        lineas: [
          { medicamento: 'Crema podológica', idProducto: 7, cantidad: 2 },
          { medicamento: 'Ibuprofeno', idProducto: null, cantidad: null },
        ],
      })
    ).toEqual([{ idProducto: '7', cantidad: '2' }])
    expect(describirLinea({ medicamento: 'Crema podológica', cantidad: 2, frecuencia: 'cada noche' })).toBe(
      'Crema podológica · cantidad: 2 · cada noche'
    )
  })

  it('cambia y quita filas sin mutar, y nunca deja la lista vacia', () => {
    const lineas = [IBUPROFENO, LINEA_VACIA]
    const cambiadas = cambiarLinea(lineas, 1, 'medicamento', 'Crema')
    expect(cambiadas[1].medicamento).toBe('Crema')
    expect(lineas[1].medicamento).toBe('')
    expect(quitarLinea(lineas, 0)).toEqual([LINEA_VACIA])
    expect(quitarLinea([IBUPROFENO], 0)).toEqual([LINEA_VACIA])
  })

  it('describe una linea emitida en una frase, saltando lo que no se indico', () => {
    expect(describirLinea(IBUPROFENO)).toBe('Ibuprofeno 400 mg · 1 tableta · cada 8 horas · 5 días')
    expect(describirLinea({ medicamento: 'Crema', dosis: null, frecuencia: '2 veces al día', duracion: null })).toBe(
      'Crema · 2 veces al día'
    )
  })
})
