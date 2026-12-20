import { describe, expect, it } from 'vitest'
import { GRUPOS_MODULOS } from '../../app/layout/modulos.js'
import { ADMINISTRADOR, JEFE_AREA, RECEPCION } from '../../pruebas/utilidades.jsx'
import {
  esAdministracion,
  esCajaOAdministrador,
  moduloVisible,
  puedeCobrar,
  puedeGestionarCitas,
  puedeGestionarPacientes,
  puedeVerHistoriaClinica,
  rolesQueAsigna,
  sedesAjenas,
  sedesQueGestiona,
} from './roles.js'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América' }
const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids' }

function visiblesPara(usuario) {
  return GRUPOS_MODULOS.flatMap((grupo) => grupo.modulos)
    .filter((modulo) => modulo.ruta && moduloVisible(modulo, usuario))
    .map((modulo) => modulo.clave)
}

describe('Jefe de área (ADR-123)', () => {
  it('gestiona como la administración: agenda, cobros, caja y reportes', () => {
    expect(esAdministracion(JEFE_AREA)).toBe(true)
    expect(puedeGestionarCitas(JEFE_AREA)).toBe(true)
    expect(esCajaOAdministrador(JEFE_AREA)).toBe(true)
    expect(esAdministracion(RECEPCION)).toBe(false)
  })

  it('ve los módulos de administración menos la Auditoría', () => {
    const suyos = visiblesPara(JEFE_AREA)
    for (const clave of ['usuarios', 'especialistas', 'inventario', 'productos', 'procedimientos', 'parametros', 'sedes', 'caja', 'reportes']) {
      expect(suyos).toContain(clave)
    }
    expect(suyos).not.toContain('auditoria')
    expect(visiblesPara(ADMINISTRADOR)).toContain('auditoria')
    expect(visiblesPara(RECEPCION)).not.toContain('usuarios')
  })

  it('solo asigna sus sedes y roles que no son de administración', () => {
    const roles = [
      { id: 1, nombre: 'ADMINISTRADOR' },
      { id: 2, nombre: 'RECEPCION' },
      { id: 5, nombre: 'JEFE_AREA' },
    ]
    expect(rolesQueAsigna(roles, JEFE_AREA).map((rol) => rol.nombre)).toEqual(['RECEPCION'])
    expect(rolesQueAsigna(roles, ADMINISTRADOR)).toHaveLength(3)
    expect(sedesQueGestiona([AMERICA, KIDS], JEFE_AREA)).toEqual([AMERICA])
    expect(sedesQueGestiona([AMERICA, KIDS], ADMINISTRADOR)).toEqual([AMERICA, KIDS])
    expect(sedesAjenas([AMERICA, KIDS], JEFE_AREA)).toEqual([KIDS])
    expect(sedesAjenas([AMERICA, KIDS], ADMINISTRADOR)).toEqual([])
  })
})

describe('roles combinados: Recepcion y Caja (2026-12-14)', () => {
  const recepcionYCaja = { roles: ['RECEPCION', 'CAJA'] }

  it('Caja sola no ve la historia clinica; con Recepcion, si', () => {
    expect(puedeVerHistoriaClinica({ roles: ['CAJA'] })).toBe(false)
    expect(puedeVerHistoriaClinica(recepcionYCaja)).toBe(true)
  })

  it('suma lo de los dos roles: gestiona citas y pacientes, cobra y ve la caja', () => {
    expect(puedeGestionarCitas(recepcionYCaja)).toBe(true)
    expect(puedeGestionarPacientes(recepcionYCaja)).toBe(true)
    expect(puedeCobrar(recepcionYCaja)).toBe(true)
    expect(esCajaOAdministrador(recepcionYCaja)).toBe(true)
  })
})
