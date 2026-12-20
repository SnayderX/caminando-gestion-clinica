import { beforeEach, describe, expect, it } from 'vitest'
import { borrarSesion, guardarSesion, leerSesion } from './almacenSesion.js'

describe('almacenSesion', () => {
  beforeEach(() => window.sessionStorage.clear())

  it('guarda y recupera la sesion', () => {
    guardarSesion({ token: 'abc', expiraEn: '2999-01-01T00:00:00Z' })
    expect(leerSesion()).toEqual({ token: 'abc', expiraEn: '2999-01-01T00:00:00Z' })
  })

  it('descarta y borra una sesion caducada', () => {
    guardarSesion({ token: 'abc', expiraEn: '2000-01-01T00:00:00Z' })
    expect(leerSesion()).toBeNull()
    expect(window.sessionStorage.getItem('caminando.sesion')).toBeNull()
  })

  it('tolera contenido corrupto o sin token', () => {
    window.sessionStorage.setItem('caminando.sesion', '{no es json')
    expect(leerSesion()).toBeNull()
    window.sessionStorage.setItem('caminando.sesion', JSON.stringify({ expiraEn: null }))
    expect(leerSesion()).toBeNull()
  })

  it('borrarSesion deja el almacen vacio', () => {
    guardarSesion({ token: 'abc', expiraEn: null })
    borrarSesion()
    expect(leerSesion()).toBeNull()
  })
})
