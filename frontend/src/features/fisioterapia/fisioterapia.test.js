import { describe, expect, it } from 'vitest'
import {
  CURVA,
  alturaDeDolor,
  avanceEnDecenas,
  claseDeEstadoPlan,
  datosDesdeEvaluacionFisioterapeutica,
  etiquetaDeEstadoPlan,
  evaluacionFisioterapeuticaParaApi,
  planActivoDe,
  planNuevoDesde,
  planParaApi,
  planesCerradosDe,
  puntosCurvaDolor,
  siguienteSesionDe,
} from './fisioterapia.js'

const ACTIVO = { id: 2, estado: 'ACTIVO', sesionesRealizadas: 3, sesionesPrevistas: 8 }
const ABANDONADO = { id: 1, estado: 'ABANDONADO', sesionesRealizadas: 2, sesionesPrevistas: 6 }

describe('estado del plan', () => {
  it('traduce cada estado con su etiqueta y su tono, y no inventa los desconocidos', () => {
    expect(etiquetaDeEstadoPlan('ACTIVO')).toBe('Activo')
    expect(claseDeEstadoPlan('COMPLETADO')).toBe('etiqueta--exito')
    expect(claseDeEstadoPlan('ABANDONADO')).toBe('etiqueta--aviso')
    expect(etiquetaDeEstadoPlan('OTRO')).toBe('OTRO')
    expect(claseDeEstadoPlan(undefined)).toBe('')
  })

  it('separa el unico plan activo de los cerrados', () => {
    expect(planActivoDe([ACTIVO, ABANDONADO])).toBe(ACTIVO)
    expect(planActivoDe([ABANDONADO])).toBeNull()
    expect(planActivoDe(undefined)).toBeNull()
    expect(planesCerradosDe([ACTIVO, ABANDONADO])).toEqual([ABANDONADO])
  })

  it('anuncia la siguiente sesion y el avance en decenas sin pasar de 100', () => {
    expect(siguienteSesionDe(ACTIVO)).toBe(4)
    expect(siguienteSesionDe(null)).toBeNull()
    expect(avanceEnDecenas(ACTIVO)).toBe(40)
    expect(avanceEnDecenas({ sesionesRealizadas: 9, sesionesPrevistas: 8 })).toBe(100)
    expect(avanceEnDecenas({ sesionesRealizadas: 0, sesionesPrevistas: 8 })).toBe(0)
  })
})

describe('formularios', () => {
  it('la evaluacion viaja con nulos donde no hay texto y numeros donde los hay', () => {
    const datos = {
      fecha: '2026-03-01',
      motivo: ' Dolor lumbar ',
      zonaAfectada: '',
      inicioEvolucion: '',
      dolor: '7',
      rangoMovimiento: '',
      fuerzaMuscular: '4/5',
      pruebasFuncionales: '',
      objetivo: '',
      sesionesPrevistas: '',
    }
    expect(evaluacionFisioterapeuticaParaApi(datos)).toEqual({
      fecha: '2026-03-01',
      motivo: 'Dolor lumbar',
      zonaAfectada: null,
      inicioEvolucion: null,
      dolor: 7,
      rangoMovimiento: null,
      fuerzaMuscular: '4/5',
      pruebasFuncionales: null,
      objetivo: null,
      sesionesPrevistas: null,
    })
  })

  it('la ficha guardada vuelve al formulario como texto, y sin ficha arranca con la fecha de hoy', () => {
    const desdeApi = datosDesdeEvaluacionFisioterapeutica({
      fecha: '2026-03-01',
      dolor: 0,
      sesionesPrevistas: 8,
      motivo: null,
    })
    expect(desdeApi.dolor).toBe('0')
    expect(desdeApi.sesionesPrevistas).toBe('8')
    expect(desdeApi.motivo).toBe('')
    expect(datosDesdeEvaluacionFisioterapeutica(null).fecha).toMatch(/^\d{4}-\d{2}-\d{2}$/)
  })

  it('el plan nuevo propone objetivo y sesiones desde la evaluacion, y el cuerpo va con numero', () => {
    const nuevo = planNuevoDesde({ objetivo: 'Recuperar movilidad', sesionesPrevistas: 8 })
    expect(nuevo.objetivo).toBe('Recuperar movilidad')
    expect(nuevo.sesionesPrevistas).toBe('8')
    expect(planNuevoDesde(null).sesionesPrevistas).toBe('')
    expect(planParaApi({ objetivo: '  ', sesionesPrevistas: '6', fechaInicio: '2026-03-01' })).toEqual({
      objetivo: null,
      sesionesPrevistas: 6,
      fechaInicio: '2026-03-01',
    })
  })
})

describe('curva de dolor', () => {
  it('reparte una columna por sesion y solo dibuja las que registraron dolor', () => {
    const puntos = puntosCurvaDolor([
      { numero: 1, dolor: 10 },
      { numero: 2, dolor: null },
      { numero: 3, dolor: 0 },
    ])
    expect(puntos.map((p) => p.numero)).toEqual([1, 3])
    expect(puntos[0].x).toBe(CURVA.margenX)
    expect(puntos[1].x).toBe(CURVA.ancho - CURVA.margenX)
    // Dolor 10 arriba del todo, dolor 0 en la base.
    expect(puntos[0].y).toBe(CURVA.margenY)
    expect(puntos[1].y).toBe(CURVA.alto - CURVA.margenY)
    expect(alturaDeDolor(5)).toBe(CURVA.alto / 2)
  })

  it('con una sola sesion el punto va centrado, y sin sesiones no hay puntos', () => {
    expect(puntosCurvaDolor([{ numero: 1, dolor: 4 }])[0].x).toBe(CURVA.ancho / 2)
    expect(puntosCurvaDolor([])).toEqual([])
  })
})
