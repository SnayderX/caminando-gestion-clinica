import { describe, expect, it } from 'vitest'
import {
  DATOS_VACIOS,
  datosDesdeSede,
  datosParaApi,
  describirGrupo,
  normalizarCodigo,
  sinElCampo,
  validarCodigo,
  validarDatosSede,
} from './datosSede.js'

describe('validarDatosSede', () => {
  it('exige el nombre y acota los largos', () => {
    expect(validarDatosSede(DATOS_VACIOS)).toEqual({
      nombre: 'Escribe el nombre de la sede.',
    })
    expect(
      validarDatosSede({
        nombre: 'Kids',
        direccion: 'x'.repeat(201),
        telefono: '9'.repeat(31),
      })
    ).toEqual({
      direccion: 'No puede superar los 200 caracteres.',
      telefono: 'No puede superar los 30 caracteres.',
    })
    expect(
      validarDatosSede({ nombre: 'Kids', direccion: '', telefono: '' })
    ).toEqual({})
  })
})

describe('validarCodigo', () => {
  it('acepta de 2 a 5 letras o numeros, en cualquier caja, sin espacios', () => {
    expect(validarCodigo('am')).toBeNull()
    expect(validarCodigo('KID2')).toBeNull()
    expect(validarCodigo('')).toBe('Elige un código para la sede.')
    expect(validarCodigo('A')).toBe('Debe tener entre 2 y 5 caracteres.')
    expect(validarCodigo('DEMASIADO')).toBe(
      'Debe tener entre 2 y 5 caracteres.'
    )
    expect(validarCodigo('A M')).toBe(
      'Solo admite letras y números, sin espacios.'
    )
  })

  it('normaliza a mayusculas', () => {
    expect(normalizarCodigo('  am ')).toBe('AM')
  })
})

describe('conversiones', () => {
  it('convierte la sede de la API en formulario y de vuelta con nulos', () => {
    const datos = datosDesdeSede({
      id: 1,
      codigo: 'AM',
      nombre: 'América',
      direccion: null,
      telefono: '044 100 100',
      activa: true,
    })
    expect(datos).toEqual({
      nombre: 'América',
      direccion: '',
      telefono: '044 100 100',
    })
    expect(datosParaApi({ ...datos, nombre: ' América ' })).toEqual({
      nombre: 'América',
      direccion: null,
      telefono: '044 100 100',
    })
  })

  it('quita el aviso de un campo sin tocar los demas', () => {
    const errores = { nombre: 'a', telefono: 'b' }
    expect(sinElCampo(errores, 'nombre')).toEqual({ telefono: 'b' })
    expect(sinElCampo(errores, 'direccion')).toBe(errores)
  })
})

describe('describirGrupo', () => {
  it('dice con que sedes comparte pacientes, o que con ninguna (ADR-127)', () => {
    expect(describirGrupo([])).toBe('No comparte pacientes con otra sede.')
    expect(describirGrupo(undefined)).toBe('No comparte pacientes con otra sede.')
    expect(describirGrupo([{ nombre: 'Kids' }])).toBe('Comparte pacientes con Kids.')
    expect(describirGrupo([{ nombre: 'Kids' }, { nombre: 'Larco' }, { nombre: 'Lima' }])).toBe(
      'Comparte pacientes con Kids, Larco y Lima.'
    )
  })
})
