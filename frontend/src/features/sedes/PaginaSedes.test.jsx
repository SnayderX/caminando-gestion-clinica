import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import {
  ADMINISTRADOR,
  RECEPCION,
  errorApi,
  renderizarConSesion,
  simularApi,
} from '../../pruebas/utilidades.jsx'
import PaginaSedes from './PaginaSedes.jsx'

const AMERICA = { id: 1, codigo: 'AM', nombre: 'América', activa: true }
const KIDS = { id: 2, codigo: 'KI', nombre: 'Kids', activa: true }
const ANTIGUA = { id: 3, codigo: 'AN', nombre: 'Antigua', activa: false }

function renderizarComoAdministrador() {
  return renderizarConSesion(<PaginaSedes />, {
    usuario: ADMINISTRADOR,
    ruta: '/sedes',
  })
}

describe('PaginaSedes', () => {
  it('muestra el estado de carga y luego cada sede con su enlace, codigo y estado', async () => {
    simularApi([{ ruta: '/api/sedes', cuerpo: [AMERICA] }])

    renderizarComoAdministrador()

    expect(screen.getByText('Cargando el listado…')).toBeInTheDocument()
    expect(await screen.findByRole('link', { name: /América/ })).toHaveAttribute(
      'href',
      '/sedes/1'
    )
    expect(screen.getByText(/1 sede\./)).toBeInTheDocument()
    expect(
      within(screen.getByRole('table')).getByRole('cell', { name: 'AM' })
    ).toBeInTheDocument()
    expect(screen.getByText('Activa')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Nueva sede/ })).toHaveAttribute(
      'href',
      '/sedes/nueva'
    )
  })

  it('ordena con las inactivas al final y filtra por texto y estado', async () => {
    simularApi([{ ruta: '/api/sedes', cuerpo: [ANTIGUA, KIDS, AMERICA] }])

    renderizarComoAdministrador()
    await screen.findByText(/3 sedes\./)

    const nombres = () =>
      within(screen.getByRole('table'))
        .getAllByRole('rowheader')
        .map((celda) => celda.querySelector('.tabla__nombre').textContent)
    // "Antigua" iria primero por alfabeto, pero esta inactiva.
    expect(nombres()).toEqual(['América', 'Kids', 'Antigua'])
    expect(screen.getByText('Inactiva')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Estado'), {
      target: { value: 'inactivas' },
    })
    expect(nombres()).toEqual(['Antigua'])
    expect(screen.getByText('1 de 3')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Estado'), { target: { value: '' } })
    fireEvent.change(screen.getByLabelText('Buscar sedes'), {
      target: { value: 'ki' },
    })
    expect(nombres()).toEqual(['Kids'])

    fireEvent.change(screen.getByLabelText('Buscar sedes'), {
      target: { value: 'zzz' },
    })
    expect(
      screen.getByText('Ninguna sede coincide con los filtros.')
    ).toBeInTheDocument()
  })

  it('sin ninguna sede lo dice en vez de pintar una tabla vacia', async () => {
    simularApi([{ ruta: '/api/sedes', cuerpo: [] }])

    renderizarComoAdministrador()

    expect(
      await screen.findByText('Todavía no hay ninguna sede.')
    ).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('traduce el error del backend a un aviso legible', async () => {
    simularApi([
      {
        ruta: '/api/sedes',
        ...errorApi(403, 'acceso_denegado', 'Sin permisos.'),
      },
    ])

    renderizarComoAdministrador()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Tu usuario no tiene permisos para esta operación.'
    )
    await waitFor(() =>
      expect(screen.queryByText('Cargando el listado…')).not.toBeInTheDocument()
    )
  })

  it('a quien no es Administrador no le pide nada y se lo dice (RB-17)', () => {
    const { llamadas } = simularApi([])

    renderizarConSesion(<PaginaSedes />, { usuario: RECEPCION, ruta: '/sedes' })

    expect(
      screen.getByText('Tu usuario no tiene acceso a la gestión de sedes.')
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: /Nueva sede/ })
    ).not.toBeInTheDocument()
    expect(llamadas).toHaveLength(0)
  })
})
