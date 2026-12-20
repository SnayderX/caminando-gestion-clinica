import { describe, expect, it } from 'vitest'
import {
  alternarId,
  datosDesdeUsuario,
  datosParaApi,
  sinElCampo,
  validarDatosUsuario,
} from './datosUsuario.js'

describe('validarDatosUsuario', () => {
  it('exige al menos un rol y acota el largo de los nombres', () => {
    expect(validarDatosUsuario({ nombres: '', apellidos: '', idsRoles: [], idsSedes: [] })).toEqual({
      idsRoles: 'Elige al menos un rol.',
    })
    expect(
      validarDatosUsuario({ nombres: 'a'.repeat(101), apellidos: '', idsRoles: [1], idsSedes: [] })
    ).toHaveProperty('nombres')
    expect(validarDatosUsuario({ nombres: 'Ana', apellidos: '', idsRoles: [1], idsSedes: [] })).toEqual({})
  })
})

describe('ayudas del formulario', () => {
  it('alternarId agrega o quita sin mutar', () => {
    const base = [1, 2]
    expect(alternarId(base, 3)).toEqual([1, 2, 3])
    expect(alternarId(base, 1)).toEqual([2])
    expect(base).toEqual([1, 2])
  })

  it('sinElCampo devuelve el mismo objeto si el campo no estaba', () => {
    const errores = { nombres: 'x' }
    expect(sinElCampo(errores, 'apellidos')).toBe(errores)
    expect(sinElCampo(errores, 'nombres')).toEqual({})
  })
})

describe('ida y vuelta con la API', () => {
  it('datosDesdeUsuario y datosParaApi convierten vacios en nulos y nulos en vacios', () => {
    const usuario = {
      nombres: null,
      apellidos: 'Quispe',
      roles: [{ id: 2, nombre: 'RECEPCION' }],
      sedes: [{ id: 1, codigo: 'AM' }],
    }

    const datos = datosDesdeUsuario(usuario)
    expect(datos).toEqual({ nombres: '', apellidos: 'Quispe', idsRoles: [2], idsSedes: [1] })
    expect(datosParaApi({ ...datos, apellidos: '  Quispe ' })).toEqual({
      nombres: null,
      apellidos: 'Quispe',
      idsRoles: [2],
      idsSedes: [1],
    })
  })
})
