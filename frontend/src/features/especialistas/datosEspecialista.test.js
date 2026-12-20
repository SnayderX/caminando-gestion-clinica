import { describe, expect, it } from 'vitest'
import {
  datosDesdeEspecialista,
  datosParaApi,
  inicialesDe,
  validarDatosEspecialista,
} from './datosEspecialista.js'

describe('validarDatosEspecialista', () => {
  it('exige al menos una sede (RB-05) y deja la especialidad opcional (ADR-060)', () => {
    const sinSede = { nombres: '', apellidos: '', idsSedes: [], idsEspecialidades: [] }
    expect(validarDatosEspecialista(sinSede)).toEqual({ idsSedes: 'Elige al menos una sede.' })
    expect(validarDatosEspecialista({ ...sinSede, idsSedes: [1] })).toEqual({})
  })
})

describe('ida y vuelta con la API', () => {
  it('precarga sedes y especialidades por id y las devuelve tal cual', () => {
    const especialista = {
      nombres: 'Rosa',
      apellidos: null,
      sedes: [{ id: 1 }, { id: 2 }],
      especialidades: [{ id: 7, nombre: 'Podología' }],
    }

    const datos = datosDesdeEspecialista(especialista)
    expect(datos).toEqual({ nombres: 'Rosa', apellidos: '', idsSedes: [1, 2], idsEspecialidades: [7] })
    expect(datosParaApi(datos)).toEqual({
      nombres: 'Rosa',
      apellidos: null,
      idsSedes: [1, 2],
      idsEspecialidades: [7],
    })
  })
})

describe('inicialesDe', () => {
  it('usa las dos primeras palabras del nombre para mostrar', () => {
    expect(inicialesDe('Carmen Aguirre')).toBe('CA')
    expect(inicialesDe(undefined)).toBe('?')
  })
})
